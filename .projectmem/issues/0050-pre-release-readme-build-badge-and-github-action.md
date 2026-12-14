# #0050 Pre-release README build badge and GitHub Actions workflow URL both return HTTP 404 for public requests. Avoid a broken badge or implying remote CI passed.

- 2026-12-14T22:54:40Z `issue`: Pre-release README build badge and GitHub Actions workflow URL both return HTTP 404 for public requests. Avoid a broken badge or implying remote CI passed. [README.md:8]
- 2026-12-14T22:54:49Z `attempt`: Used a static build badge explicitly labeled passed locally, linked to the tracked workflow. Reserve a live CI badge for when GitHub serves the workflow publicly. (partial)
- 2026-12-14T22:55:08Z `fix`: All four pre-release README badges returned HTTP 200 with the correct SVG labels, including 'build: passed locally'. Link targets the existing .github/workflows/build.yml.
