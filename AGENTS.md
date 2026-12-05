# Event-Libris repository instructions

## Local Docker workflow

- Use the root `docker-compose.yml` and the Compose project `event-libris-local`
  for normal development. Start it with `Run-Event-Libris.cmd` on Windows or
  the equivalent command in the README. Reuse its containers, service names,
  images, networks, and named volumes across sessions and branches.
- Before starting or rebuilding services, inspect the existing stack with
  `docker compose --env-file .env --profile email ps -a`. If the required
  services are healthy and match the code being tested, use them as-is.
  Start only the required service and its Compose dependencies for focused
  work. Rebuild the affected service when its source or image inputs changed.
- Keep the default project name. Do not create a project, image tag, custom
  container name, or parallel Docker stack per phase, branch, or agent run.
  Use Compose service names for container-to-container connections and retain
  the port conventions documented in the README.
- Use the full launcher when email testing is needed. The default Compose
  configuration runs the API stack and Kafka. Profile `email` adds only
  `notificationworker` and `mailpit`. The `keycloak-profile` job completing
  with exit code 0 is normal.
- The canonical stack uses its own Axon Server and Redis. Axon gRPC is
  `axonserver:8124` inside Compose and `localhost:18124` from Windows.
  Redis is `redis:6379` inside Compose and `localhost:6380` from Windows.
  Leave any separately managed Windows Axon process or standalone Redis
  alone unless the user asks to change it.
- Reuse the ignored local `.env` and persistent volumes. Use the launcher
  to bootstrap a missing `.env`. Use `stop` for routine shutdown.
  User approval is required to remove volumes or data, run Docker prune,
  or stop or remove workloads outside the task.
- Use an isolated stack only when a test truly needs a clean database,
  different versions, or fault injection that would disrupt the shared
  stack. Use a task-specific project name and free ports, contain the
  test to that project, and clean up its temporary containers and networks
  after verification. Preserve persistent data unless deletion was authorized.

## Phase delivery

- Read `docs/implementation-plan.md` before continuing an implementation phase
  and record verified outcomes there.
- After a phase is implemented and verified, commit and push it to a new
  descriptive branch. Reuse the existing branch when the phase continues
  the same topic. Exclude local secrets, IDE files, and generated artifacts.
