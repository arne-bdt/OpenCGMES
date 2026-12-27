# feat: read, derive and check DX-PROF descriptions of profiles

- Branch: `dx-prof`, commit `3a325a8`
- Base: the branch `header-forms` (`81fab33`), because it uses `CimProfile.isMeantBy`. Make this pull request after that one.
- Related: discussion [#165](https://github.com/SOPTIM/OpenCGMES/discussions/165). This is phase 1 and most of phase 2 of the plan.

## Motivation

A SHACL validation of one profile often needs data of other profiles, and the schema that declares the
subclasses. If they are missing, the validation reports no error, but it examines less. ENTSO-E states these
facts in one DX-PROF file for each CGMES 3.0 profile. OpenCGMES did not read these files, and most other
profiles have none.

## Changes

| Module | Type | Function |
| --- | --- | --- |
| `cimxml` | `ProfProfile`, `ProfResource`, `ProfRole` | Read the published form, create a description, write RDF/XML |
| `cimvocabcheck-core` | `ProfCatalog` | Find the profile and the dependencies of each SHACL file; `closure`, `derive`, `plan` |
| `cimvocabcheck-core` | `ProfDependency` | One dependency with its kind (vocabulary, hierarchy) and the terms as evidence |
| `cimvocabcheck-core` | `ProfFinding` | Problems in a description: PROF-001, 002, 004, 010 to 014 |
| `cimvocabcheck-core` | `InstanceGraphs`, `ValidationPlan` | Which graphs and schemas each SHACL file needs |

The documentation page `library-and-tests.md` has a new section.

## Differences from the plan in the discussion

- `ProfCatalog` and `ValidationPlan` are in `cimvocabcheck-core` and not in `cimxml`. Without a description,
  they need the analysis of the shapes.
- PROF-002 and PROF-010 are warnings, not errors. The files of ENTSO-E themselves cause them.
- PROF-013 is a warning, because the decision in the discussion is that a cycle is an error in the shapes.
- PROF-014 is new: the EQ file also contains the shapes of the boundary, and their IRI names the boundary.
- Not included: PROF-003, 005, 020, 021, 030 to 032, the commands of the CLI, and the language server.

## API and compatibility

Only additions. No existing method changes, and there are no new libraries.

## Tests

- `TestProfProfile`: 6 new tests. `ProfCatalogTest`: 17 new tests with small vocabularies of their own.
- `mvn -f cimxml/pom.xml install`: 107 tests, 0 failures, 21 skipped (the submodules with the ENTSO-E files were not there).
- `mvn -f cimvocabcheck/core/pom.xml install`: 526 tests, 0 failures, 41 skipped for the same reason. Spotless, SpotBugs,
  Checkstyle, PMD and the coverage limits pass.
- cimnemom uses the same code with the published PROF, RDFS and a part of the SHACL files of CGMES 3.0.
