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

/**
 * Logique d'une partie en ligne, sans dépendance à Cloudflare. Le relais ne connaît pas les règles
 * des échecs : il vérifie à qui est le trait, tient la pendule et garde la liste des coups. La
 * légalité des coups et la fin de partie sont vérifiées par les deux applications.
 * Toutes les heures sont en millisecondes ; `now` est toujours fourni par l'appelant.
 */

export type Color = "white" | "black";

/** Place dans la salle : 0 pour le créateur, 1 pour l'invité. Elle ne change pas à la revanche. */
export type Seat = 0 | 1;

/** Fins de partie dues à la position, annoncées par le joueur qui vient de jouer. */
const CLAIMS = ["checkmate", "stalemate", "insufficient_material", "threefold_repetition", "fifty_moves"] as const;
export type Claim = (typeof CLAIMS)[number];

export interface Result {
  winner: Color | null;
  reason: Claim | "resign" | "timeout" | "draw_agreement";
}

export interface Settings {
  side: Color;
  /** Temps de départ ; 0 = sans pendule. */
  baseMs: number;
  incrementMs: number;
}

export interface Room {
  tokens: [string, string | null];
  whiteSeat: Seat;
  baseMs: number;
  incrementMs: number;
  /** Numéro de la partie dans la salle : 1, puis +1 à chaque revanche. */
  game: number;
  /** Coups en notation UCI. */
  moves: string[];
  clock: Record<Color, number>;
  /** Heure à laquelle la pendule du camp au trait a démarré, ou `null` si elle est arrêtée. */
  turnStartedAt: number | null;
  /** Fin annoncée par le dernier joueur, en attente de confirmation par l'autre. */
  claim: Claim | null;
  drawOffer: Color | null;
  rematch: Color | null;
  result: Result | null;
  updatedAt: number;
}

export type Phase = "waiting" | "playing" | "over";

/** Messages des joueurs. `game` évite qu'un message en retard agisse sur la partie suivante. */
export type Command = { game: number } & (
  | { type: "move"; ply: number; uci: string; end?: Claim }
  | { type: "confirm" }
  | { type: "resign" }
  | { type: "draw" }
  | { type: "decline_draw" }
  | { type: "rematch" }
);

export type ErrorCode =
  | "bad_message"
  | "wrong_game"
  | "not_playing"
  | "not_over"
  | "not_your_turn"
  | "out_of_sync"
  | "nothing_to_confirm"
  | "too_many_moves";

export class CommandError extends Error {
  constructor(readonly code: ErrorCode) {
    super(code);
  }
}

const MINUTE = 60_000;
const HOUR = 60 * MINUTE;

/** Durée de conservation d'une salle après son dernier changement, selon la phase. */
export const TTL_MS: Record<Phase, number> = {
  waiting: 24 * HOUR,
  playing: 7 * 24 * HOUR,
  over: HOUR,
};

/** Garde-fou : la règle des 50 coups borne une partie réelle à moins de 12 000 demi-coups. */
export const MAX_PLIES = 12_000;

const MAX_BASE_SECONDS = 3 * 3600;
const MAX_INCREMENT_SECONDS = 60;

export const otherColor = (color: Color): Color => (color === "white" ? "black" : "white");

/** Lit les réglages envoyés à la création ; `null` s'ils sont invalides. */
export function parseSettings(value: unknown, random: () => number = Math.random): Settings | null {
  if (typeof value !== "object" || value === null) return null;
  const { side, baseSeconds, incrementSeconds } = value as Record<string, unknown>;
  if (side !== "white" && side !== "black" && side !== "random") return null;
  if (!isIntegerIn(baseSeconds, 0, MAX_BASE_SECONDS)) return null;
  if (!isIntegerIn(incrementSeconds, 0, baseSeconds === 0 ? 0 : MAX_INCREMENT_SECONDS)) return null;
  return {
    side: side === "random" ? (random() < 0.5 ? "white" : "black") : side,
    baseMs: baseSeconds * 1000,
    incrementMs: incrementSeconds * 1000,
  };
}

/** Lit un message de joueur ; `null` s'il est invalide. */
export function parseCommand(text: string): Command | null {
  let value: unknown;
  try {
    value = JSON.parse(text);
  } catch {
    return null;
  }
  if (typeof value !== "object" || value === null) return null;
  const { type, game, ply, uci, end } = value as Record<string, unknown>;
  if (!isIntegerIn(game, 1, Number.MAX_SAFE_INTEGER)) return null;
  switch (type) {
    case "move":
      if (!isIntegerIn(ply, 0, MAX_PLIES)) return null;
      if (typeof uci !== "string" || !/^[a-h][1-8][a-h][1-8][qrbn]?$/.test(uci)) return null;
      if (end !== undefined && !CLAIMS.includes(end as Claim)) return null;
      return { type, game, ply, uci, end: end as Claim | undefined };
    case "confirm":
    case "resign":
    case "draw":
    case "decline_draw":
    case "rematch":
      return { type, game };
    default:
      return null;
  }
}

function isIntegerIn(value: unknown, min: number, max: number): value is number {
  return Number.isInteger(value) && (value as number) >= min && (value as number) <= max;
}

export function newRoom(settings: Settings, creatorToken: string, now: number): Room {
  return {
    tokens: [creatorToken, null],
    whiteSeat: settings.side === "white" ? 0 : 1,
    baseMs: settings.baseMs,
    incrementMs: settings.incrementMs,
    game: 1,
    ...freshGame(settings.baseMs),
    updatedAt: now,
  };
}

function freshGame(baseMs: number) {
  return {
    moves: [] as string[],
    clock: { white: baseMs, black: baseMs },
    turnStartedAt: null,
    claim: null,
    drawOffer: null,
    rematch: null,
    result: null,
  };
}

export function phase(room: Room): Phase {
  if (room.tokens[1] === null) return "waiting";
  return room.result === null ? "playing" : "over";
}

export const colorOf = (room: Room, seat: Seat): Color => (seat === room.whiteSeat ? "white" : "black");

export const turn = (room: Room): Color => (room.moves.length % 2 === 0 ? "white" : "black");

/**
 * Place du joueur qui présente [token]. Un jeton inconnu prend la place de l'invité si elle est
 * libre ; `null` si la salle est complète.
 */
export function takeSeat(room: Room, token: string, now: number): { seat: Seat; joined: boolean } | null {
  if (token === room.tokens[0]) return { seat: 0, joined: false };
  if (token === room.tokens[1]) return { seat: 1, joined: false };
  if (room.tokens[1] !== null) return null;
  room.tokens[1] = token;
  room.updatedAt = now;
  return { seat: 1, joined: true };
}

/** Temps restant de [color] à l'instant [now]. */
export function remaining(room: Room, color: Color, now: number): number {
  const elapsed = room.turnStartedAt !== null && color === turn(room) ? Math.max(0, now - room.turnStartedAt) : 0;
  return Math.max(0, room.clock[color] - elapsed);
}

/** Termine la partie si le camp au trait n'a plus de temps. Renvoie vrai si le drapeau est tombé. */
export function checkFlag(room: Room, now: number): boolean {
  if (room.turnStartedAt === null) return false;
  const color = turn(room);
  if (remaining(room, color, now) > 0) return false;
  finish(room, { winner: otherColor(color), reason: "timeout" }, now);
  return true;
}

/** Prochaine heure à laquelle la salle doit se réveiller : chute du drapeau ou expiration. */
export function nextAlarm(room: Room): number {
  const expiry = expiresAt(room);
  if (room.turnStartedAt === null) return expiry;
  return Math.min(expiry, room.turnStartedAt + room.clock[turn(room)]);
}

export const expiresAt = (room: Room): number => room.updatedAt + TTL_MS[phase(room)];

function finish(room: Room, result: Result, now: number): void {
  // Fige le temps affiché au moment de la fin.
  const color = turn(room);
  room.clock[color] = remaining(room, color, now);
  room.turnStartedAt = null;
  room.claim = null;
  room.drawOffer = null;
  room.result = result;
  room.updatedAt = now;
}

/** Applique le message du joueur [color] ; lève [CommandError] sans rien changer s'il est refusé. */
export function applyCommand(room: Room, color: Color, command: Command, now: number): void {
  if (command.game !== room.game) throw new CommandError("wrong_game");
  const current = phase(room);
  if (command.type === "rematch") {
    if (current !== "over") throw new CommandError("not_over");
    if (room.rematch === otherColor(color)) {
      room.whiteSeat = room.whiteSeat === 0 ? 1 : 0;
      room.game += 1;
      Object.assign(room, freshGame(room.baseMs));
    } else {
      room.rematch = color;
    }
    room.updatedAt = now;
    return;
  }
  if (current !== "playing") throw new CommandError("not_playing");
  switch (command.type) {
    case "move":
      playMove(room, color, command, now);
      break;
    case "confirm":
      // Le camp au trait reconnaît la fin annoncée par son adversaire.
      if (room.claim === null || color !== turn(room)) throw new CommandError("nothing_to_confirm");
      finish(
        room,
        { winner: room.claim === "checkmate" ? otherColor(color) : null, reason: room.claim },
        now,
      );
      break;
    case "resign":
      finish(room, { winner: otherColor(color), reason: "resign" }, now);
      break;
    case "draw":
      if (room.drawOffer === otherColor(color)) {
        finish(room, { winner: null, reason: "draw_agreement" }, now);
      } else {
        room.drawOffer = color;
      }
      break;
    case "decline_draw":
      if (room.drawOffer === otherColor(color)) room.drawOffer = null;
      break;
  }
  room.updatedAt = now;
}

function playMove(room: Room, color: Color, move: Command & { type: "move" }, now: number): void {
  if (move.ply !== room.moves.length) throw new CommandError("out_of_sync");
  if (color !== turn(room)) throw new CommandError("not_your_turn");
  if (room.moves.length >= MAX_PLIES) throw new CommandError("too_many_moves");
  if (room.turnStartedAt !== null) {
    room.clock[color] = remaining(room, color, now) + room.incrementMs;
  }
  room.moves.push(move.uci);
  // Jouer revient à refuser la nulle proposée par l'adversaire, et à contester la fin annoncée.
  if (room.drawOffer === otherColor(color)) room.drawOffer = null;
  room.claim = move.end ?? null;
  // La pendule démarre après le premier coup de chaque camp. Elle est arrêtée tant qu'une fin est
  // annoncée : seul celui qui l'annonce y perdrait, une fausse annonce ne sert donc à rien.
  const timed = room.baseMs > 0 && room.moves.length >= 2 && room.claim === null;
  room.turnStartedAt = timed ? now : null;
}

/** Message complet envoyé à un joueur après chaque changement. */
export function stateMessage(room: Room, seat: Seat, opponentOnline: boolean, now: number) {
  return {
    type: "state" as const,
    phase: phase(room),
    game: room.game,
    you: colorOf(room, seat),
    opponentOnline,
    baseSeconds: room.baseMs / 1000,
    incrementSeconds: room.incrementMs / 1000,
    moves: room.moves,
    clock: {
      whiteMs: remaining(room, "white", now),
      blackMs: remaining(room, "black", now),
      running: room.turnStartedAt === null ? null : turn(room),
    },
    claim: room.claim,
    drawOffer: room.drawOffer,
    rematch: room.rematch,
    result: room.result,
  };
}

export type StateMessage = ReturnType<typeof stateMessage>;
