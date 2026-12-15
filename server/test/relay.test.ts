/*
 * SimpleChess - jeu d'échecs pour Android
 * Copyright (C) 2026 Christophe de Labrouhe
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

import { evictDurableObject, runDurableObjectAlarm, runInDurableObject } from "cloudflare:test";
import { env, exports } from "cloudflare:workers";
import { describe, expect, it } from "vitest";
import { type Room, type StateMessage, TTL_MS } from "../src/game";

const ORIGIN = "https://relais.test";
const ALICE = "alice-alice-alice-alice";
const BOB = "bob-bob-bob-bob-bob-bob";

type ServerMessage = StateMessage | { type: "error"; code: string };

/** Connexion d'un joueur : garde les messages reçus jusqu'à ce que le test les lise. */
class Player {
  private readonly inbox: ServerMessage[] = [];
  private wake: (() => void) | undefined;
  readonly closed: Promise<number>;

  constructor(readonly ws: WebSocket) {
    ws.addEventListener("message", (event) => {
      this.inbox.push(JSON.parse(event.data as string) as ServerMessage);
      this.wake?.();
    });
    this.closed = new Promise((resolve) => ws.addEventListener("close", (event) => resolve(event.code)));
    ws.accept();
  }

  async next(): Promise<ServerMessage> {
    while (this.inbox.length === 0) await new Promise<void>((resolve) => (this.wake = resolve));
    return this.inbox.shift()!;
  }

  async state(): Promise<StateMessage> {
    const message = await this.next();
    if (message.type !== "state") throw new Error(`état attendu, reçu ${JSON.stringify(message)}`);
    return message;
  }

  send(message: object): void {
    this.ws.send(JSON.stringify(message));
  }
}

function post(body: unknown, token = ALICE): Promise<Response> {
  return exports.default.fetch(`${ORIGIN}/v1/games`, {
    method: "POST",
    headers: { Authorization: `Bearer ${token}` },
    body: JSON.stringify(body),
  });
}

async function create(settings = { side: "white", baseSeconds: 180, incrementSeconds: 2 }): Promise<string> {
  const response = await post(settings);
  expect(response.status).toBe(201);
  return (await response.json<{ code: string }>()).code;
}

function open(code: string, token: string): Promise<Response> {
  return exports.default.fetch(`${ORIGIN}/v1/games/${code}`, {
    headers: { Upgrade: "websocket", Authorization: `Bearer ${token}` },
  });
}

async function connect(code: string, token: string): Promise<Player> {
  const response = await open(code, token);
  expect(response.status).toBe(101);
  return new Player(response.webSocket!);
}

/** Les deux joueurs connectés, messages d'arrivée déjà lus. */
async function startGame(settings?: Parameters<typeof create>[0]) {
  const code = await create(settings);
  const alice = await connect(code, ALICE);
  await alice.state();
  const bob = await connect(code, BOB);
  await Promise.all([alice.state(), bob.state()]);
  return { code, alice, bob };
}

/** Modifie directement la salle enregistrée, pour simuler le temps qui passe. */
function editRoom(code: string, edit: (room: Room) => void): Promise<void> {
  return runInDurableObject(env.ROOMS.getByName(code), (_, state) => {
    const room = state.storage.kv.get<Room>("room")!;
    edit(room);
    state.storage.kv.put("room", room);
  });
}

describe("requêtes refusées", () => {
  it("valide la création", async () => {
    expect((await post({ side: "white", baseSeconds: -1, incrementSeconds: 0 })).status).toBe(400);
    expect((await post({ side: "white", baseSeconds: 0, incrementSeconds: 0 }, "court")).status).toBe(401);
    expect((await exports.default.fetch(`${ORIGIN}/v1/games`)).status).toBe(405);
    expect((await exports.default.fetch(`${ORIGIN}/`)).status).toBe(404);
  });

  it("valide la connexion", async () => {
    const code = await create();
    expect((await exports.default.fetch(`${ORIGIN}/v1/games/${code}`)).status).toBe(426);
    expect((await open(code, "court")).status).toBe(401);
    expect((await open("ZZZZZZ", ALICE)).status).toBe(404);
  });

  it("refuse un troisième joueur", async () => {
    const { code } = await startGame();
    expect((await open(code, "carol-carol-carol-carol")).status).toBe(409);
  });
});

describe("partie en ligne", () => {
  it("met les joueurs en relation et transmet les coups", async () => {
    const code = await create();
    expect(code).toMatch(/^[A-HJ-NP-Z2-9]{6}$/);
    const alice = await connect(code, ALICE);
    expect(await alice.state()).toMatchObject({ phase: "waiting", you: "white", opponentOnline: false });

    // Le code saisi en minuscules est accepté.
    const bob = await connect(code.toLowerCase(), BOB);
    expect(await bob.state()).toMatchObject({ phase: "playing", you: "black", opponentOnline: true, baseSeconds: 180 });
    expect(await alice.state()).toMatchObject({ phase: "playing", opponentOnline: true });

    alice.send({ type: "move", game: 1, ply: 0, uci: "e2e4" });
    expect(await bob.state()).toMatchObject({ moves: ["e2e4"], clock: { running: null } });
    expect(await alice.state()).toMatchObject({ moves: ["e2e4"] });
    bob.send({ type: "move", game: 1, ply: 1, uci: "e7e5" });
    expect(await alice.state()).toMatchObject({ moves: ["e2e4", "e7e5"], clock: { running: "white" } });
  });

  it("répond par une erreur puis l'état, au seul joueur fautif", async () => {
    const { alice, bob } = await startGame();
    bob.send({ type: "move", game: 1, ply: 0, uci: "e7e5" });
    expect(await bob.next()).toEqual({ type: "error", code: "not_your_turn" });
    expect(await bob.state()).toMatchObject({ moves: [] });
    bob.ws.send("x".repeat(300));
    expect(await bob.next()).toEqual({ type: "error", code: "bad_message" });
    await bob.state();
    alice.send({ type: "resign", game: 1 });
    expect(await alice.state()).toMatchObject({ result: { winner: "black", reason: "resign" } });
  });

  it("garde chaque joueur à sa place après la revanche", async () => {
    const { alice, bob } = await startGame();
    alice.send({ type: "resign", game: 1 });
    await Promise.all([alice.state(), bob.state()]);
    alice.send({ type: "rematch", game: 1 });
    await Promise.all([alice.state(), bob.state()]);
    bob.send({ type: "rematch", game: 1 });
    expect(await alice.state()).toMatchObject({ game: 2, you: "black", phase: "playing" });
    expect(await bob.state()).toMatchObject({ game: 2, you: "white" });
    bob.send({ type: "move", game: 2, ply: 0, uci: "d2d4" });
    expect(await alice.state()).toMatchObject({ moves: ["d2d4"] });
  });
});

describe("coupures", () => {
  it("prévient l'adversaire, puis rend toute la partie à la reconnexion", async () => {
    const { code, alice, bob } = await startGame();
    alice.send({ type: "move", game: 1, ply: 0, uci: "e2e4" });
    await Promise.all([alice.state(), bob.state()]);
    bob.ws.close(1000);
    expect(await alice.state()).toMatchObject({ opponentOnline: false, moves: ["e2e4"] });

    const again = await connect(code, BOB);
    expect(await again.state()).toMatchObject({ you: "black", moves: ["e2e4"], opponentOnline: true });
    expect(await alice.state()).toMatchObject({ opponentOnline: true });
  });

  it("remplace l'ancienne connexion sans annoncer de départ", async () => {
    const { code, alice, bob } = await startGame();
    const again = await connect(code, BOB);
    expect(await bob.closed).toBe(4001);
    expect(await again.state()).toMatchObject({ opponentOnline: true });
    expect(await alice.state()).toMatchObject({ opponentOnline: true });
    // Le message suivant est bien le coup, pas l'annonce d'un départ.
    alice.send({ type: "move", game: 1, ply: 0, uci: "e2e4" });
    expect(await alice.state()).toMatchObject({ moves: ["e2e4"], opponentOnline: true });
  });

  it("survit à la mise en sommeil de la salle", async () => {
    const { code, alice, bob } = await startGame();
    alice.send({ type: "move", game: 1, ply: 0, uci: "e2e4" });
    await Promise.all([alice.state(), bob.state()]);
    await evictDurableObject(env.ROOMS.getByName(code));
    bob.send({ type: "move", game: 1, ply: 1, uci: "e7e5" });
    expect(await alice.state()).toMatchObject({ moves: ["e2e4", "e7e5"], opponentOnline: true });
  });
});

describe("alarmes", () => {
  async function afterTwoMoves() {
    const game = await startGame();
    game.alice.send({ type: "move", game: 1, ply: 0, uci: "e2e4" });
    await Promise.all([game.alice.state(), game.bob.state()]);
    game.bob.send({ type: "move", game: 1, ply: 1, uci: "e7e5" });
    await Promise.all([game.alice.state(), game.bob.state()]);
    return game;
  }

  it("programme la chute du drapeau et l'annonce aux deux joueurs", async () => {
    const { code, alice, bob } = await afterTwoMoves();
    const stub = env.ROOMS.getByName(code);
    const alarm = await runInDurableObject(stub, (_, state) => state.storage.getAlarm());
    expect(Math.abs(alarm! - (Date.now() + 180_000))).toBeLessThan(5_000);

    await editRoom(code, (room) => (room.turnStartedAt! -= 180_000));
    expect(await runDurableObjectAlarm(stub)).toBe(true);
    const over = { phase: "over", result: { winner: "black", reason: "timeout" }, clock: { whiteMs: 0 } };
    expect(await alice.state()).toMatchObject(over);
    expect(await bob.state()).toMatchObject(over);
  });

  it("refuse un coup arrivé après la chute du drapeau", async () => {
    const { code, alice } = await afterTwoMoves();
    await editRoom(code, (room) => (room.turnStartedAt! -= 180_000));
    alice.send({ type: "move", game: 1, ply: 2, uci: "g1f3" });
    expect(await alice.state()).toMatchObject({ moves: ["e2e4", "e7e5"], result: { reason: "timeout" } });
  });

  it("se reprogramme si elle sonne trop tôt", async () => {
    const { code } = await afterTwoMoves();
    const stub = env.ROOMS.getByName(code);
    await runDurableObjectAlarm(stub);
    expect(await runInDurableObject(stub, (_, state) => state.storage.getAlarm())).not.toBeNull();
  });

  it("efface la salle expirée et ferme les connexions", async () => {
    const { code, alice } = await startGame();
    const stub = env.ROOMS.getByName(code);
    await editRoom(code, (room) => (room.updatedAt -= TTL_MS.playing));
    await runDurableObjectAlarm(stub);
    expect(await alice.closed).toBe(4002);
    expect(await runInDurableObject(stub, (_, state) => state.storage.getAlarm())).toBeNull();
    expect((await open(code, ALICE)).status).toBe(404);
  });
});
