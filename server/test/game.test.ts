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

import { describe, expect, it } from "vitest";
import {
  applyCommand,
  checkFlag,
  type Claim,
  type Color,
  type Command,
  expiresAt,
  newRoom,
  nextAlarm,
  parseCommand,
  parseSettings,
  phase,
  remaining,
  type Room,
  takeSeat,
  TTL_MS,
} from "../src/game";

const T0 = 1_000_000;

/** Partie 3 + 2 à deux joueurs, le créateur a les Blancs. */
function started(baseMs = 180_000, incrementMs = 2_000): Room {
  const room = newRoom({ side: "white", baseMs, incrementMs }, "createur", T0);
  takeSeat(room, "invite", T0);
  return room;
}

function play(room: Room, uci: string, now: number, end?: Claim): void {
  const color: Color = room.moves.length % 2 === 0 ? "white" : "black";
  applyCommand(room, color, { type: "move", game: room.game, ply: room.moves.length, uci, end }, now);
}

function send(room: Room, color: Color, type: Exclude<Command["type"], "move">, now = T0): void {
  applyCommand(room, color, { type, game: room.game }, now);
}

describe("lecture des messages", () => {
  it("accepte des réglages valides et tire la couleur au sort", () => {
    const settings = { side: "random", baseSeconds: 900, incrementSeconds: 10 };
    expect(parseSettings(settings, () => 0.2)).toEqual({ side: "white", baseMs: 900_000, incrementMs: 10_000 });
    expect(parseSettings(settings, () => 0.8)?.side).toBe("black");
  });

  it.each([
    null,
    "texte",
    {},
    { side: "red", baseSeconds: 0, incrementSeconds: 0 },
    { side: "white", baseSeconds: -1, incrementSeconds: 0 },
    { side: "white", baseSeconds: 1.5, incrementSeconds: 0 },
    { side: "white", baseSeconds: "60", incrementSeconds: 0 },
    { side: "white", baseSeconds: 60, incrementSeconds: 61 },
    { side: "white", baseSeconds: 0, incrementSeconds: 2 },
  ])("refuse les réglages %j", (value) => {
    expect(parseSettings(value)).toBeNull();
  });

  it("lit un coup, avec ou sans fin annoncée", () => {
    expect(parseCommand('{"type":"move","game":1,"ply":0,"uci":"e7e8q"}')).toMatchObject({ uci: "e7e8q" });
    expect(parseCommand('{"type":"move","game":1,"ply":3,"uci":"d8h4","end":"checkmate"}')).toMatchObject({
      end: "checkmate",
    });
  });

  it.each([
    "pas du json",
    "null",
    '{"type":"move","game":1,"ply":0,"uci":"e2e9"}',
    '{"type":"move","game":1,"ply":0,"uci":"e7e8k"}',
    '{"type":"move","game":1,"ply":-1,"uci":"e2e4"}',
    '{"type":"move","game":1,"ply":0,"uci":"e2e4","end":"resign"}',
    '{"type":"move","ply":0,"uci":"e2e4"}',
    '{"type":"resign"}',
    '{"type":"inconnu","game":1}',
  ])("refuse le message %s", (text) => {
    expect(parseCommand(text)).toBeNull();
  });
});

describe("places", () => {
  it("donne la place libre à l'invité, puis refuse un troisième joueur", () => {
    const room = newRoom({ side: "black", baseMs: 0, incrementMs: 0 }, "createur", T0);
    expect(phase(room)).toBe("waiting");
    expect(takeSeat(room, "createur", T0)).toEqual({ seat: 0, joined: false });
    expect(takeSeat(room, "invite", T0)).toEqual({ seat: 1, joined: true });
    expect(phase(room)).toBe("playing");
    expect(takeSeat(room, "invite", T0)).toEqual({ seat: 1, joined: false });
    expect(takeSeat(room, "intrus", T0)).toBeNull();
    expect(room.whiteSeat).toBe(1);
  });
});

describe("coups", () => {
  it("vérifie le trait, le numéro du coup et celui de la partie", () => {
    const room = started();
    const move = { type: "move", game: 1, ply: 0, uci: "e2e4" } as const;
    expect(() => applyCommand(room, "black", move, T0)).toThrow("not_your_turn");
    expect(() => applyCommand(room, "white", { ...move, ply: 1 }, T0)).toThrow("out_of_sync");
    expect(() => applyCommand(room, "white", { ...move, game: 2 }, T0)).toThrow("wrong_game");
    applyCommand(room, "white", move, T0);
    expect(() => applyCommand(room, "white", move, T0)).toThrow("out_of_sync");
    expect(room.moves).toEqual(["e2e4"]);
  });

  it("refuse de jouer sans adversaire ou après la fin", () => {
    const waiting = newRoom({ side: "white", baseMs: 0, incrementMs: 0 }, "createur", T0);
    expect(() => play(waiting, "e2e4", T0)).toThrow("not_playing");
    const room = started();
    send(room, "black", "resign");
    expect(room.result).toEqual({ winner: "white", reason: "resign" });
    expect(() => play(room, "e2e4", T0)).toThrow("not_playing");
  });
});

describe("pendule", () => {
  it("démarre après le premier coup de chaque camp, puis ajoute l'incrément", () => {
    const room = started();
    play(room, "e2e4", T0 + 50_000);
    play(room, "e7e5", T0 + 90_000);
    expect(room.clock).toEqual({ white: 180_000, black: 180_000 });
    play(room, "g1f3", T0 + 100_000);
    expect(room.clock).toEqual({ white: 172_000, black: 180_000 });
    expect(remaining(room, "black", T0 + 103_000)).toBe(177_000);
    expect(remaining(room, "white", T0 + 103_000)).toBe(172_000);
  });

  it("fait tomber le drapeau à l'heure prévue, pas avant", () => {
    const room = started();
    play(room, "e2e4", T0);
    play(room, "e7e5", T0);
    const deadline = T0 + 180_000;
    expect(nextAlarm(room)).toBe(deadline);
    expect(checkFlag(room, deadline - 1)).toBe(false);
    expect(checkFlag(room, deadline)).toBe(true);
    expect(room.result).toEqual({ winner: "black", reason: "timeout" });
    expect(room.clock.white).toBe(0);
  });

  it("ne tourne jamais dans une partie sans pendule", () => {
    const room = started(0, 0);
    play(room, "e2e4", T0);
    play(room, "e7e5", T0);
    expect(checkFlag(room, T0 + 1e9)).toBe(false);
    expect(nextAlarm(room)).toBe(expiresAt(room));
  });
});

describe("fin annoncée", () => {
  it("arrête la pendule puis attend la confirmation de l'adversaire", () => {
    const room = started();
    for (const uci of ["f2f3", "e7e5", "g2g4"]) play(room, uci, T0);
    play(room, "d8h4", T0 + 1_000, "checkmate");
    expect(phase(room)).toBe("playing");
    expect(checkFlag(room, T0 + 1e9)).toBe(false);
    expect(() => send(room, "black", "confirm")).toThrow("nothing_to_confirm");
    send(room, "white", "confirm");
    expect(room.result).toEqual({ winner: "black", reason: "checkmate" });
  });

  it("donne une nulle pour les autres fins", () => {
    const room = started();
    play(room, "e2e4", T0, "stalemate");
    send(room, "black", "confirm");
    expect(room.result).toEqual({ winner: null, reason: "stalemate" });
  });

  it("est contestée en jouant : la pendule repart", () => {
    const room = started();
    for (const uci of ["e2e4", "e7e5"]) play(room, uci, T0);
    play(room, "g1f3", T0, "checkmate");
    play(room, "b8c6", T0 + 60_000);
    expect(room.claim).toBeNull();
    expect(room.clock.black).toBe(180_000);
    expect(room.turnStartedAt).toBe(T0 + 60_000);
  });
});

describe("nulle par accord et revanche", () => {
  it("conclut la nulle quand les deux camps la demandent", () => {
    const room = started();
    send(room, "white", "draw");
    send(room, "white", "draw");
    expect(phase(room)).toBe("playing");
    send(room, "black", "draw");
    expect(room.result).toEqual({ winner: null, reason: "draw_agreement" });
  });

  it("retire la proposition si l'adversaire la refuse ou joue", () => {
    const room = started();
    send(room, "white", "draw");
    send(room, "white", "decline_draw");
    expect(room.drawOffer).toBe("white");
    send(room, "black", "decline_draw");
    expect(room.drawOffer).toBeNull();
    send(room, "white", "draw");
    play(room, "e2e4", T0);
    expect(room.drawOffer).toBe("white");
    play(room, "e7e5", T0);
    expect(room.drawOffer).toBeNull();
  });

  it("relance une partie couleurs inversées, insensible aux messages de la précédente", () => {
    const room = started();
    play(room, "e2e4", T0);
    expect(() => send(room, "white", "rematch")).toThrow("not_over");
    send(room, "white", "resign");
    send(room, "white", "rematch");
    expect(phase(room)).toBe("over");
    send(room, "black", "rematch");
    expect(room).toMatchObject({ game: 2, whiteSeat: 1, moves: [], result: null, rematch: null });
    expect(room.clock).toEqual({ white: 180_000, black: 180_000 });
    expect(() => applyCommand(room, "white", { type: "resign", game: 1 }, T0)).toThrow("wrong_game");
  });
});

describe("expiration", () => {
  it("dépend de la phase et du dernier changement", () => {
    const room = newRoom({ side: "white", baseMs: 0, incrementMs: 0 }, "createur", T0);
    expect(expiresAt(room)).toBe(T0 + TTL_MS.waiting);
    takeSeat(room, "invite", T0 + 10);
    expect(expiresAt(room)).toBe(T0 + 10 + TTL_MS.playing);
    send(room, "white", "resign", T0 + 20);
    expect(expiresAt(room)).toBe(T0 + 20 + TTL_MS.over);
  });
});
