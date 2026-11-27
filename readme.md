# Briventory

Briventory manages an **inventory** and the **orders** of LEGO® and compatible parts. Its catalogue is the one of
[BrickLink](https://www.bricklink.com); it also connects to [Rebrickable](https://rebrickable.com) and
[BrickSet](https://brickset.com).

> LEGO® is a trademark of the LEGO Group, which does not sponsor, authorize or endorse this software.

## Features

- **Accounts**: sign-in with e-mail and password, sign-up of the first administrator on the first start, account
  settings (name, e-mail, password). Repeated failed sign-ins are slowed down, and the session of an account locked
  or deleted meanwhile ends at its next request.
- **External services**: each account keeps its own BrickLink, BrickSet and Rebrickable tokens.
- **Storage**: lockers and their sizes, containers and their types, private or shared.
- **Maintenance mode**: while the database is not at the version the application expects, or while no administrator
  exists, every page shows the maintenance page; `/status` then tells which of the two is missing (outside maintenance,
  it answers `400`).

## Running with Docker

The image is published on the GitHub Container Registry: `ghcr.io/vjbricks/briventory` (`latest`, a version such as
`0.1.0`, or `preview` for the development version).

```shell
cd docker
cp briventory.env.example .env   # then fill BRIVENTORY_SECRET_KEY and BRIVENTORY_DB_PASSWORD
docker compose up -d
```

The application listens on port 9000. Each service it needs comes bundled, and can be replaced by an existing one:

| Service | Bundled (profile of `COMPOSE_PROFILES`) | External |
|---|---|---|
| PostgreSQL 19 | `local-postgres`, loaded with the schema of `conf/database` | remove the profile, set `BRIVENTORY_DB_HOST`, `BRIVENTORY_DB_PORT`, `BRIVENTORY_DB_NAME`, `BRIVENTORY_DB_USER`, `BRIVENTORY_DB_PASSWORD` |

### Configuration

| Variable | Default | Meaning |
|---|---|---|
| `BRIVENTORY_SECRET_KEY` | random at the first start | Secret key of Play (sessions, CSRF); set it to keep the sessions across restarts |
| `BRIVENTORY_HOST` | none | Host name the application is reached at (e.g. `briventory.example.org`); requests to another host than `localhost` are refused |
| `BRIVENTORY_DB_HOST` | `localhost` | Host of the PostgreSQL database |
| `BRIVENTORY_DB_PORT` | `5432` | Port of the database |
| `BRIVENTORY_DB_NAME` | `briventory-dev` | Name of the database |
| `BRIVENTORY_DB_USER` | `briventory` | User of the database |
| `BRIVENTORY_DB_PASSWORD` | `briventory` | Password of the database |

A complete configuration file mounted on `/app/production.conf` replaces the generated one.

## Development

See [contributing.md](contributing.md).

## Licence

[MIT](LICENSE).
