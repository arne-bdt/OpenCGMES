# chore(deps): update Apache Jena to 6.4.0

- Branch: `jena-6.4`, commit `56b54ce`
- Base: `d0d925f7b9d8fab791bd24b98e9c525e8da8fb5b` (`main` of SOPTIM/OpenCGMES)

## Motivation

OpenCGMES uses Jena 6.2.0. An application that uses a newer Jena together with `cimxml` has to override the
version itself.

## Changes

- `ver.jena` 6.2.0 → 6.4.0 in `cimxml`, `cimvocabcheck/core` and `cimvocabcheck/lsp`. The three values must be
  equal.
- Regenerate `cimvocabcheck/sbom/maven/bom.json` and `THIRD-PARTY.txt` with `scripts/generate-sbom.sh maven`.
  Jena brings newer versions of its own dependencies, for example Caffeine 3.3.1, Protobuf 4.36.2, Thrift
  0.25.0 and Gson 2.15.0. `commons-lang3` is now there in one version only.
- The documentation of `cimxml` named Jena 6.1.0. It now names 6.4.0.

## API and compatibility

No source change was necessary. Users of `cimxml` get Jena 6.4.0 transitively.

## Tests

- `mvn clean verify` in the root, with all submodules: 935 tests, 0 failures (cimxml 81, cimvocabcheck core 509,
  CLI 37, LSP 226, cimxml-cli 82). Spotless, Checkstyle, SpotBugs, PMD and JaCoCo are part of this run.
- Compilation with `-Dmaven.compiler.failOnWarning=true`: no warnings.
- Before the update, the SBOM script gave no difference. The SBOM changes thus come only from the update.
- The license check of the SBOM script accepts all licenses.
- Not tested: the VS Code extension, the IntelliJ plugin and the Docker images.

## Open points

- Renovate opens separate pull requests for `cimxml` and `cimvocabcheck`. Is one common pull request for Jena
  better for you? The versions must stay equal.
