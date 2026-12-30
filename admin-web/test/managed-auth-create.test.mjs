import assert from "node:assert/strict";
import test from "node:test";
import { managedAuthCreateDuplicate } from "../src/lib/managed-auth-create.mjs";

test("recognises Better Auth duplicate email responses", () => {
  assert.equal(
    managedAuthCreateDuplicate({ status: 400 }, { code: "USER_ALREADY_EXISTS_USE_ANOTHER_EMAIL" }),
    true,
  );
  assert.equal(
    managedAuthCreateDuplicate({ status: 400 }, { error: { code: "USER_ALREADY_EXISTS" } }),
    true,
  );
  assert.equal(
    managedAuthCreateDuplicate({ status: 400 }, { message: "User already exists. Use another email." }),
    true,
  );
  assert.equal(managedAuthCreateDuplicate({ status: 409 }, {}), true);
  assert.equal(managedAuthCreateDuplicate({ status: 422 }, { code: "USER_ALREADY_EXISTS_USE_ANOTHER_EMAIL" }), true);
});

test("does not mislabel validation or permission failures as duplicates", () => {
  assert.equal(managedAuthCreateDuplicate({ status: 422 }, { code: "INVALID_ROLE_TYPE" }), false);
  assert.equal(managedAuthCreateDuplicate({ status: 400 }, { code: "INVALID_EMAIL" }), false);
  assert.equal(
    managedAuthCreateDuplicate({ status: 403 }, { code: "YOU_ARE_NOT_ALLOWED_TO_CREATE_USERS" }),
    false,
  );
  assert.equal(managedAuthCreateDuplicate({ status: 200 }, { message: "already exists" }), false);
});
