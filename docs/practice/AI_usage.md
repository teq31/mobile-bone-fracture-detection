# Use of AI Tools - practice for students and SonarCloud

**Tool:** Claude Opus 5.6 (Anthropic), via Claude Code, with access to the local repository.

**Prompts** (translated from Romanian):
1. *(with the team's holiday plan and screenshots of the group chat)* "Analyse what I gave you and what is on
   GitHub and, without making changes, tell me the situation and the plan of attack."
2. "Let's do everything now (everything with the deadline until January 2)."

3. *(after the GitHub login)* "OK, done." The AI then compared the API with the app's contract in pull request #34 and
   changed the backend to match it.

**What the AI did:** wrote the tests first, then the practice API, the SonarCloud step in the CI and this
documentation; ran the whole test suite and called the API over HTTP on the built jar.

**What it changed in existing code:** `PracticeAttempt` was an empty class and now computes the score;
`DetectionGroup.intersectionOverUnion` became public so practice uses the same IoU as the model comparison.
