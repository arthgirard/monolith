import { describe, expect, it } from "vitest";
import { call, register } from "./helpers";

const ADMIN = "admin-test-secret";
const release = (code: string, secret?: string) => call("POST", `/admin/rescues/${code}/release`, undefined, secret);

describe("rescue codes", () => {
  it("gives the same open code twice", async () => {
    const user = await register();
    const first = await call("POST", "/rescue", {}, user);
    const second = await call("POST", "/rescue", {}, user);
    expect(first.status).toBe(200);
    expect(first.body.code).toMatch(/^[2-9A-HJKMNP-Z]{8}$/);
    expect(second.body.code).toBe(first.body.code);
  });

  it("is not released until the admin says so", async () => {
    const user = await register();
    const { code } = (await call("POST", "/rescue", {}, user)).body;
    expect(await call("GET", "/rescue", undefined, user)).toEqual({ status: 200, body: { code, released: false } });
  });

  it("releases with the admin secret, in any case and with a dash", async () => {
    const user = await register();
    const { code } = (await call("POST", "/rescue", {}, user)).body as { code: string };
    const typed = `${code.slice(0, 4).toLowerCase()}-${code.slice(4).toLowerCase()}`;
    expect((await release(typed, ADMIN)).status).toBe(204);
    expect((await call("GET", "/rescue", undefined, user)).body).toEqual({ code, released: true });
  });

  it("refuses a wrong or missing secret", async () => {
    const user = await register();
    const { code } = (await call("POST", "/rescue", {}, user)).body;
    expect((await release(code, "nope")).status).toBe(401);
    expect((await release(code)).status).toBe(401);
    expect((await call("GET", "/rescue", undefined, user)).body.released).toBe(false);
  });

  it("404s an unknown code, and a user with none", async () => {
    expect((await release("ZZZZ2222", ADMIN)).status).toBe(404);
    const user = await register();
    expect((await call("GET", "/rescue", undefined, user)).status).toBe(404);
  });

  it("replaces a released code with a new one on the next POST", async () => {
    const user = await register();
    const { code } = (await call("POST", "/rescue", {}, user)).body;
    await release(code, ADMIN);
    const next = (await call("POST", "/rescue", {}, user)).body.code;
    expect(next).not.toBe(code);
    expect((await call("GET", "/rescue", undefined, user)).body).toEqual({ code: next, released: false });
  });

  it("requires a phone token", async () => {
    expect((await call("POST", "/rescue", {})).status).toBe(401);
  });
});
