# Render edition

- Replaced MySQL with PostgreSQL, including local Compose.
- Added schema-validated free web + PostgreSQL + Key Value blueprint.
- Required generated JWT secret, Render port binding, DB/Redis env settings.
- Added health endpoint and explicit single-instance local-cache profile.
- Added bounded JVM memory, non-root JRE, tests in Docker builds.
- Fixed Redis balance serialization and deferred Redis eviction until DB commit.
- Added three deployment smoke tests; 18 tests total.
- Added GitHub/Render steps, current limits and unverified areas to README.
