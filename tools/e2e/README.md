# End-to-end walkthrough

Drives the real UI against the real service layer (desktop dev server) through all three roles:
check-in → care → medication → photo consent → Whoops Report → pick-up with ID check → director alerts,
billing, reports, demo clock → blocked court-order pick-up. Saves a screenshot per step in `shots/`.

```bash
./gradlew :desktop:run &                      # http://localhost:8080
npm i playwright-core
CHROME_PATH=/path/to/chrome node tools/e2e/walk.js http://localhost:8080/
```
