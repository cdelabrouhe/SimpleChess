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

import { DurableObject } from "cloudflare:workers";
import {
  applyCommand,
  checkFlag,
  colorOf,
  CommandError,
  expiresAt,
  newRoom,
  nextAlarm,
  parseCommand,
  parseSettings,
  stateMessage,
  takeSeat,
  type Room,
  type Seat,
  type Settings,
} from "./game";

/** Codes de fermeture des WebSockets (plage 4000-4999 réservée aux applications). */
const CLOSE_REPLACED = 4001;
const CLOSE_EXPIRED = 4002;

/** Sans I, O, 0 ni 1, trop faciles à confondre quand on dicte le code. */
const CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const CODE_LENGTH = 6;
const CODE_ATTEMPTS = 5;

const MAX_MESSAGE_LENGTH = 256;

export default {
  async fetch(request, env): Promise<Response> {
    const path = new URL(request.url).pathname;
    if (path === "/v1/games") {
      if (request.method !== "POST") return failure(405, "method_not_allowed");
      return createGame(request, env);
    }
    const code = /^\/v1\/games\/([A-Za-z0-9]{6})$/.exec(path)?.[1].toUpperCase();
    if (code === undefined) return failure(404, "not_found");
    if (request.headers.get("Upgrade")?.toLowerCase() !== "websocket") return failure(426, "websocket_expected");
    if (bearerToken(request) === null) return failure(401, "bad_token");
    return env.ROOMS.getByName(code).fetch(request);
  },
} satisfies ExportedHandler<Env>;

async function createGame(request: Request, env: Env): Promise<Response> {
  const token = bearerToken(request);
  if (token === null) return failure(401, "bad_token");
  const settings = parseSettings(await request.json().catch(() => null));
  if (settings === null) return failure(400, "bad_settings");
  for (let attempt = 0; attempt < CODE_ATTEMPTS; attempt++) {
    const code = randomCode();
    if (await env.ROOMS.getByName(code).create(settings, token)) return Response.json({ code }, { status: 201 });
  }
  return failure(503, "no_code_available");
}

function randomCode(): string {
  // 32 lettres possibles : le reste de la division d'un octet par 32 est sans biais.
  const bytes = crypto.getRandomValues(new Uint8Array(CODE_LENGTH));
  return Array.from(bytes, (byte) => CODE_ALPHABET[byte % CODE_ALPHABET.length]).join("");
}

/** Jeton secret tiré au hasard par l'application : il identifie le joueur dans sa salle. */
function bearerToken(request: Request): string | null {
  return /^Bearer ([A-Za-z0-9_-]{22,64})$/.exec(request.headers.get("Authorization") ?? "")?.[1] ?? null;
}

function failure(status: number, error: string): Response {
  return Response.json({ error }, { status });
}

/**
 * Une salle de jeu, retrouvée par son code. L'état est relu du stockage à chaque événement : l'objet
 * peut donc être mis en sommeil entre deux coups sans couper les connexions.
 */
export class GameRoom extends DurableObject<Env> {
  /** Crée la salle ; faux si ce code est déjà pris. */
  async create(settings: Settings, token: string): Promise<boolean> {
    if (this.load() !== undefined) return false;
    await this.save(newRoom(settings, token, Date.now()));
    return true;
  }

  override async fetch(request: Request): Promise<Response> {
    const room = this.load();
    const token = bearerToken(request);
    if (token === null) return failure(401, "bad_token");
    if (room === undefined) return failure(404, "unknown_code");
    const now = Date.now();
    const place = takeSeat(room, token, now);
    if (place === null) return failure(409, "game_full");
    if (checkFlag(room, now) || place.joined) await this.save(room);

    // Reconnexion : l'ancienne connexion, peut-être déjà morte, est remplacée.
    for (const old of this.sockets(place.seat)) old.close(CLOSE_REPLACED, "replaced");
    const { 0: client, 1: server } = new WebSocketPair();
    this.ctx.acceptWebSocket(server, [String(place.seat)]);
    this.broadcast(room);
    return new Response(null, { status: 101, webSocket: client });
  }

  override async webSocketMessage(ws: WebSocket, message: string | ArrayBuffer): Promise<void> {
    const room = this.load();
    if (room === undefined) return ws.close(CLOSE_EXPIRED, "expired");
    const seat = this.seatOf(ws);
    const now = Date.now();
    // Le drapeau a pu tomber juste avant l'arrivée du message, qui n'a alors plus d'effet.
    if (checkFlag(room, now)) {
      await this.save(room);
      this.broadcast(room);
      return;
    }
    const command =
      typeof message === "string" && message.length <= MAX_MESSAGE_LENGTH ? parseCommand(message) : null;
    try {
      if (command === null) throw new CommandError("bad_message");
      applyCommand(room, colorOf(room, seat), command, now);
    } catch (error) {
      if (!(error instanceof CommandError)) throw error;
      // L'état qui suit l'erreur permet à l'application de se recaler.
      ws.send(JSON.stringify({ type: "error", code: error.code }));
      this.sendState(ws, room);
      return;
    }
    await this.save(room);
    this.broadcast(room);
  }

  override async webSocketClose(ws: WebSocket): Promise<void> {
    this.announceDeparture(ws);
  }

  override async webSocketError(ws: WebSocket): Promise<void> {
    this.announceDeparture(ws);
  }

  override async alarm(): Promise<void> {
    const room = this.load();
    if (room === undefined) return;
    const now = Date.now();
    if (checkFlag(room, now)) {
      await this.save(room);
      this.broadcast(room);
    } else if (now >= expiresAt(room)) {
      for (const ws of this.ctx.getWebSockets()) ws.close(CLOSE_EXPIRED, "expired");
      await this.ctx.storage.deleteAlarm();
      await this.ctx.storage.deleteAll();
    } else {
      await this.ctx.storage.setAlarm(nextAlarm(room));
    }
  }

  private load(): Room | undefined {
    return this.ctx.storage.kv.get<Room>("room");
  }

  private async save(room: Room): Promise<void> {
    this.ctx.storage.kv.put("room", room);
    await this.ctx.storage.setAlarm(nextAlarm(room));
  }

  private seatOf(ws: WebSocket): Seat {
    return this.ctx.getTags(ws)[0] === "0" ? 0 : 1;
  }

  /** Connexions ouvertes d'un joueur. */
  private sockets(seat: Seat): WebSocket[] {
    return this.ctx.getWebSockets(String(seat)).filter((ws) => ws.readyState === WebSocket.OPEN);
  }

  private broadcast(room: Room): void {
    for (const seat of [0, 1] as const) for (const ws of this.sockets(seat)) this.sendState(ws, room);
  }

  private sendState(ws: WebSocket, room: Room): void {
    const seat = this.seatOf(ws);
    const opponentOnline = this.sockets(seat === 0 ? 1 : 0).length > 0;
    ws.send(JSON.stringify(stateMessage(room, seat, opponentOnline, Date.now())));
  }

  private announceDeparture(ws: WebSocket): void {
    const room = this.load();
    const seat = this.seatOf(ws);
    // Connexion remplacée par une plus récente : le joueur est toujours là.
    if (room === undefined || this.sockets(seat).some((other) => other !== ws)) return;
    for (const opponent of this.sockets(seat === 0 ? 1 : 0)) {
      opponent.send(JSON.stringify(stateMessage(room, seat === 0 ? 1 : 0, false, Date.now())));
    }
  }
}
