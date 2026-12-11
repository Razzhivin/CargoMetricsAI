# Docker deployment — pilot

## Scope
Run CargoMetricsAI alongside the existing fridge-bot.service on Ubuntu 24.04 x86_64, without modifying that service. Build off-host where possible; use Java 21 and an executable Spring Boot JAR. Telegram long polling requires only outbound HTTPS; do not publish port 8080 by default.

## Acceptance
- Build reproducible image with Maven; verify the executable JAR and run tests separately before release.
- Run as a non-root container user, with initial 512 MiB memory limit and bounded logs; measure actual RAM, CPU and photo processing before increasing load.
- Keep secrets out of Git and image layers; copy .env.example to .env on the host, chmod 600, and populate locally. Rotate previously exposed Telegram token before launch.
- Stop local polling instance before starting production. Verify Telegram and Yandex calls, admin notifications, and Fridge Bot status.
- Check trial counter persistence after restart before offering public access; implementation not verified. Do not promise durable limits until verified.
- First deployment may build locally on development PC or CI. Publish versioned images to GHCR later; no automatic production deployments.
