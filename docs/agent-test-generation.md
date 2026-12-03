# Agent workflow: from a user story to tests

The agent (Claude) turns a requirement into a test plan. The framework checks the plan and runs the tests.

## Steps

1. **Get the story.** Paste it into the session. Jira fetch is added later through the `JiraClient` interface (stub today).
2. **Write the plan.** Create `requirements/<STORY-KEY>.json` with:
   - `acceptanceCriteria`: one entry per criterion, copied exactly from the story.
   - `testCases`: each with `id` (TC-###), `title`, `layer` (UI, API, DB or PERF), `criterion` (must match an entry above), `steps`, `expected`.
3. **Validate.** `mvn -pl framework-core test` runs `RequirementsFilesTest`, which fails on any uncovered criterion, duplicate id, or incomplete case.
4. **Implement the tests** in the module for each layer:
   - UI → `ui-tests`, extend `BaseUiTest`, use page objects.
   - API → `api-tests`, use `ApiClient`.
   - DB → `db-tests`, extend `BaseDbTest`.
   - PERF → `perf-tests`, add or change a Gatling simulation.
   Put `@Tag("TC-###")` on each test method so it traces back to the plan.
5. **Run and report.** `mvn test -Dtest.groups=TC-001` or by module. Results go to the Jira ticket later.

## Rules the agent follows

- Only plan layers that exist in this repo. Don't add a layer the team has not agreed to.
- Use demo credentials and the embedded app unless the user gives an environment.
- Don't mark a criterion as covered unless a test with its `@Tag` exists and passes.
- If the story is vague, the agent proposes missing criteria and asks before adding them to the plan.

## Example

`requirements/test-project1-1.json` covers the login story: two acceptance criteria, four cases (UI and API for each). Tests `TC-001` to `TC-004` are tagged in `LoginTest` and `AuthApiTest`.
