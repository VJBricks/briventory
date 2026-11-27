-- Test fixtures, loaded by the CI/CD test job after the schema (conf/database/*.sql).
--
-- The application stays in maintenance mode while no active administrator exists (CustomHttpRequestHandler): the
-- tests that go through the HTTP stack need one. Its password is not a valid bcrypt hash, so that nobody can sign in
-- with this account.
BEGIN;

WITH account AS (
    INSERT INTO account (firstname, lastname, email, password)
    VALUES ('Fixture', 'Administrator', 'fixture.administrator@example.org', 'not-a-bcrypt-hash')
    RETURNING id
)
INSERT INTO administrator (id_account)
SELECT id FROM account;

COMMIT;
