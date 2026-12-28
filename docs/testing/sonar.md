# SonarCloud: code quality

SonarCloud reads the backend code after every push to `main` and lists bugs, code smells, duplicated
code and security problems, together with the JaCoCo coverage. The Flutter app is not analysed.

## How it works

- `backend-ci.yml` runs `mvn clean verify`, then `mvn sonar:sonar` on the same classes.
- `pom.xml` holds the organization, the project key and the path of the JaCoCo XML report.
- The step is skipped while the `SONAR_TOKEN` secret does not exist, and on pull requests.
- If SonarCloud fails, the build stays green, so the Docker image and the deploy are not blocked.

## One-time setup (the owner of the repository, @teq31)

1. Log in on https://sonarcloud.io with GitHub.
2. **+ -> Analyze new project**, import the `teq31` account as an organization (free plan) and choose
   `mobile-bone-fracture-detection`.
3. Check that the organization key is `teq31` and the project key is
   `teq31_mobile-bone-fracture-detection`. If they are different, change them in `pom.xml` and in the
   badges of `README.md`.
4. **Administration -> Analysis Method**: turn **Automatic Analysis off**. With it on, the analysis from
   GitHub Actions is refused.
5. **My Account -> Security**: generate a token. In GitHub: Settings -> Secrets and variables -> Actions ->
   New repository secret, name `SONAR_TOKEN`.
6. Actions -> Backend CI -> re-run the last run on `main`.

## Before and after the refactoring (Lab 11)

Do the setup **before** the refactoring pull requests are merged, so that the first analysis is the
"before". Each member writes in `docs/refactoring/<name>.md` what Sonar said about their code before and after.
