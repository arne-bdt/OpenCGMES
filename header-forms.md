# feat(cimxml): create and change model headers in both forms

- Branch: `header-forms`, commit `81fab33`
- Base: the branch `dcat-dataset-header` (`69d222b`). Make this pull request after that one.

## Motivation

`CimModelHeader` reads `md:FullModel` and `dcat:Dataset`. A program that writes models also needs the terms
of both forms, for example for the creation time, the version, the authority and the time. Each such program
had to write its own table.

## Changes

- `CimHeaderForm` contains the terms and the datatypes of the two forms. It creates the header of a difference
  model from the header of a full model. It also creates the header of the full model that a difference model
  produces: properties that the difference model does not contain come from the superseded model.
- `CimGraph.findCimNs` finds the CIM namespace of a graph without prefixes, for example from a triple store.
- `CimProfile.isMeantBy` checks if a reference in a model header means a profile. The IRI of a profile and the
  version IRI of its RDFS file can be different: `ap.cim4.eu/Contingency/2.3` and `ap-voc.cim4.eu/Contingency/2.3`.

## API and compatibility

Only additions. No existing method changes.

## Tests

- `TestCimHeaderForm` contains 8 new tests.
- `mvn -f cimxml/pom.xml clean verify`: 101 tests, 0 failures, 21 skipped.
