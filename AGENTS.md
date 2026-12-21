# AGENTS.md

Working rules for coding agents in this repository. They collect the feedback given to agents on
earlier branches, so most of them answer a mistake that already happened once.

## Git

- Write commit messages as Conventional Commits (`feat: ...`, `fix: ...`, `test: ...`). Commit only
  when the user asks for it.
- When a story is split into several PRs, each branch stacks on the one before it, not on `main`.
  Before you decide that a feature is missing, check the predecessor branch, and prefer
  `origin/feat/<predecessor>` over the local copy, which is often behind.

## Working with the user

- A question asks for an answer, not for a change. "Why did you X?" and "Why don't we Y?" want an
  explanation first. Change code only when the user clearly asks for it.
- Keep the change inside the task. Do not add a test class, a service, a helper or a builder that
  the task does not need. Do not rename anything or change an existing title, string, path or test
  name in passing. If you think such a change is worth it, say so and let the user decide.
- Follow the patterns the project already has. Before you introduce something (a Builder, string
  sanitizing, a custom exception class), look for it in the code. If it is not there, ask.
- When you plan a feature, ask whenever you are not sure. Do not assume.

## Comments

Names carry the meaning. A comment carries only what the code cannot say:

- configuration, where the values do not explain the choice;
- a reason that is not visible in the logic: a workaround, a framework or database constraint, a
  domain rule, or something deliberately left out.

Do not write:

- restatements of a name, a declaration, an annotation, a type or a modifier;
- English translations of a German identifier;
- paraphrases of a method body, or `@param` and `@return` tags that repeat the signature;
- section banners;
- any comment in a Flyway migration. If a reason needs a home, it goes next to the code that relies
  on it;
- a reason the line already shows.

If a comment exists because a name is vague, fix the name and delete the comment. Put an explanation
next to the line it explains, not in the method's Javadoc. A reason has one home: if the production
code states it, the test does not repeat it.

These stay: Javadoc that becomes an OpenAPI `summary` or `description` (it is the API contract), one
line naming the content of a vague domain term such as `bezeichnung`, and a surprising database
behaviour, written next to the code that depends on it.

Backend Javadoc and block comments wrap at 100 columns (code may run to 160). Spotless splits an
overlong comment line but never rejoins lines, so rewrap the whole paragraph by hand.

## Naming

- Prefer a name that makes the comment unnecessary. Put the unit or base in the name when it can be
  mistaken: `oneBasedPage`, `SEARCH_DEBOUNCE_MS`.
- Keep German domain nouns (`Projekt`, `Abrechnung`, `Nutzungsobjekt`, `Zeitraum`, `Beginn`, `Ende`)
  and write everything around them in English. Verbs are not domain nouns: `open`, not `oeffne`.
- A local name that mirrors a contract field keeps the contract's German spelling. Example: `tage`
  next to `tageUnerlaubteNutzung`. Before renaming a German identifier, check the OpenAPI spec, the
  DTOs and the migrations.

## Backend

- A slice looks like `abrechnung/`: `XEntity`, `XEntityMapper`, `XService`, `XController` and
  `XRepository` in the package root, the domain record in `domain/X`, and the DTOs with
  `XDTOMapper` in `dto/`.
- Keep data and business logic apart. Records hold data and simple derived values. The logic,
  including `from(...)` factories, lives in a `*Service`. In `berechnung`, the logic for a record
  `X` lives in `XService`, even when that is a single method.
- Do not put `@Valid` on an entity association. Hibernate never cascades it. Cascade validation
  belongs on the request DTO (`List<@Valid XRequestDTO>`).
- Do not add an index on a foreign key column. Add an index only when a measured query needs it, and
  name that query in the migration.
- A new Spring Data repository needs a `@MockitoBean` in `OpenApiSpecTest` and in
  `GeschaeftspartnerIntegrationTest`. Both mock every repository, and without it their context fails
  with `NoSuchBeanDefinitionException`.
- Never hand-edit `backend/api-spec/sonar-backend.yaml`. After changing a controller, a DTO or its
  Javadoc, regenerate it, then regenerate the frontend client:

  ```
  mvn -f backend/pom.xml clean test -Dtest=OpenApiSpecTest -Dopenapi.generate=true
  cd frontend && npm run pre-build
  ```

  The `clean` is required. Without it the Javadoc processor output can be partial, and the spec
  loses its descriptions with a green build. Check the regenerated spec for broken umlauts.
- After changing a record or a widely used signature, verify with `mvn clean test-compile`. The
  incremental compile can report success on broken call sites.
- The test profile sets `ddl-auto: create-drop`, so Hibernate rebuilds the schema from the
  entities after Flyway has run. Production validates against the migrations, so a mismatch
  between an entity and a migration shows only when the app starts against Postgres.
- `Tests run: 0` for an outer test class is normal: the tests sit in `@Nested` classes. Read the
  `Results:` block instead.

## Frontend

- Keep a mapper (`toX`) in its own `*Mapper.ts` under `src/util/<area>/`. Utilities that work on the
  mapped type go into a separate file. Reference pair: `abrechnungVersionMapper.ts` and
  `abrechnungVersionen.ts`. A helper with one consumer stays private in that consumer.
- Generic validation rules live in `src/util/validationRules.ts`, form state in
  `src/composables/<feature>Form.ts`.
- When two views duplicate a form, extract the fields into a shared component and keep both views.
  The `v-form`, the submit handler and the buttons stay in each view.
- Prefer Vuetify layout and flex over CSS heavy solutions.
- UI text follows ADR 0003 (`docs/architecture/decisions/0003-gendergerechte-sprache.md`). Gender
  labels, headings, hints and error messages; prefer a neutral rewrite. Identifiers, DTO fields,
  enum values and endpoints keep the generic masculine.
- Numbers are shown and typed the German way: `1,50`, and the dot is the thousands separator. Never
  read a dot as a decimal point. Set this once through the Vuetify locale
  (`locale: { locale: "de", messages: { de } }`), not with `decimal-separator` on one input.

## Tests

- Test names follow `given<Input>_then<Expected>`, grouped per method with `@Nested` or `describe`.
  See `docs/architecture/naming_conventions/tests.md`.
- Build the data a test needs inside the test body. Do not extract a helper that assembles an
  entity, a DTO or a request body, even when the block repeats in the next test. Name the copies
  after what tells them apart (`abrechnung0001`, `abrechnung0002`). Leave this repetition alone on a
  cleanup pass.
- Allowed: the shared `@BeforeEach` fixture, and helpers that drive the unit or read its result
  (`captureRequestedSort`, `stubFetch`, `requestedUrl`).
