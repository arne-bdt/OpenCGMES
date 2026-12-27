# fix(cimxml): accept the superseded model as predecessor of a difference model

- Branch: `difference-model-predecessor`, commit `1b0fb60`
- Base: `d0d925f7b9d8fab791bd24b98e9c525e8da8fb5b` (`main` of SOPTIM/OpenCGMES)

## Motivation

`CimDatasetGraph.differenceModelToFullModel(predecessor)` must reject a predecessor that is not in
`Model.Supersedes`. The condition was inverted. The method rejected the correct predecessor and accepted
all others:

> IllegalArgumentException: The provided predecessorFullModel dataset Model must be in current Model.Supersedes.

The existing test did not find this. Its difference model contained `Model.Supersedes` as text and not as
`rdf:resource`. The literal was not equal to the IRI of the predecessor, thus the inverted condition
accepted it.

A second error was in the same method. A difference model with only `forwardDifferences` or only
`reverseDifferences` caused a `NullPointerException`.

## Changes

- Negate the condition.
- Use an empty graph for a missing difference container.
- Correct the existing test, and add four tests: correct predecessor, wrong predecessor, no reverse
  differences, no forward differences.

## API and compatibility

No signature changes. The behaviour now agrees with the Javadoc and with `difference-models.md`.
Code that relied on the error, or that passes a model that is not superseded, now gets an
`IllegalArgumentException`.

## Tests

- All four new tests failed before the change. The two tests for missing containers failed with the
  `NullPointerException` when only the condition was corrected.
- `mvn -f cimxml/pom.xml clean verify`: 85 tests, 0 failures (81 before).

## Open points

- A `Model.Supersedes` that is written as text does not match. Is this acceptable for you?
  IEC 61970-552 files use `rdf:resource`.
