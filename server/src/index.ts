import { authenticate } from "./auth";
import { deleteBackup, getBackup, putBackup } from "./backup";
import { board } from "./board";
import { bye, computerState, getExtension, goodbye, linkComputer, listComputers, newCode, putDesktop, putOff, putSites, unlinkComputer, unlinkSelf } from "./computers";
import { createGroup, createUser, getMe, joinGroup, leaveGroup, rotateToken, updateGroup, updateMe } from "./groups";
import { HttpError, json } from "./http";
import { getRescue, postRescue, releaseRescue } from "./rescue";
import { sync } from "./sync";
import type { Env, UserRow } from "./types";

type AuthedHandler = (req: Request, env: Env, user: UserRow, now: number) => Promise<Response>;
type GroupHandler = (req: Request, env: Env, user: UserRow, now: number, groupId: string) => Promise<Response>;

export const authedRoutes: Record<string, AuthedHandler> = {
  "GET /me": getMe,
  "POST /me": updateMe,
  "POST /me/token": rotateToken,
  "POST /sync": sync,
  "PUT /backup": putBackup,
  "GET /backup": getBackup,
  "DELETE /backup": deleteBackup,
  "POST /computers/code": newCode,
  "GET /computers": listComputers,
  "PUT /desktop": putDesktop,
  "POST /rescue": postRescue,
  "GET /rescue": getRescue,
};

/** Keyed by method plus "" for /groups/:id or "/board" for /groups/:id/board. */
export const groupRoutes: Record<string, GroupHandler> = {
  "POST ": updateGroup,
  "DELETE ": leaveGroup,
  "GET /board": board,
};

const GROUP_PATH = /^\/groups\/([^/]+)(\/board)?$/;
const COMPUTER_PATH = /^\/computers\/([^/]+)$/;
const RESCUE_RELEASE_PATH = /^\/admin\/rescues\/([^/]+)\/release$/;

/** Routes a linked computer calls with its own token, which authenticates itself. */
export const computerRoutes: Record<string, (req: Request, env: Env, now: number) => Promise<Response>> = {
  "GET /computer/state": computerState,
  "PUT /computer/sites": putSites,
  "PUT /computer/off": putOff,
  "DELETE /computer": unlinkSelf,
  "POST /computer/goodbye": goodbye,
  "GET /bye": bye,
  "GET /get": (req, env) => getExtension(req, env),
};

async function route(req: Request, env: Env, now: number): Promise<Response> {
  const path = new URL(req.url).pathname;
  const key = `${req.method} ${path}`;
  if (key === "POST /users") return createUser(req, env, now);
  if (key === "POST /groups") return createGroup(req, env, now);
  if (key === "POST /join") return joinGroup(req, env, now);
  if (key === "POST /link") return linkComputer(req, env, now);
  const computerRoute = computerRoutes[key];
  if (computerRoute) return computerRoute(req, env, now);

  const rescueMatch = path.match(RESCUE_RELEASE_PATH);
  if (rescueMatch && req.method === "POST") return releaseRescue(req, env, now, rescueMatch[1]);

  const computerMatch = path.match(COMPUTER_PATH);
  if (computerMatch && req.method === "DELETE") {
    let id: string;
    try {
      id = decodeURIComponent(computerMatch[1]);
    } catch {
      throw new HttpError(404, "not_found");
    }
    return unlinkComputer(req, env, await authenticate(req, env), now, id);
  }

  const groupMatch = path.match(GROUP_PATH);
  if (groupMatch) {
    const handler = groupRoutes[`${req.method} ${groupMatch[2] ?? ""}`];
    if (!handler) throw new HttpError(404, "not_found");
    let groupId: string;
    try {
      groupId = decodeURIComponent(groupMatch[1]);
    } catch {
      throw new HttpError(404, "not_found");
    }
    return handler(req, env, await authenticate(req, env), now, groupId);
  }

  const handler = authedRoutes[key];
  if (!handler) throw new HttpError(404, "not_found");
  return handler(req, env, await authenticate(req, env), now);
}

export default {
  async fetch(req: Request, env: Env): Promise<Response> {
    try {
      return await route(req, env, Date.now());
    } catch (e) {
      if (e instanceof HttpError) return json({ error: e.code }, e.status);
      return json({ error: "internal" }, 500);
    }
  },
} satisfies ExportedHandler<Env>;
