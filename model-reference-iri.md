# fix(cimxml): keep the IRIs of other models in the header when writing

- Branch: `model-reference-iri`, commit `0be403c`
- Base: `d0d925f7b9d8fab791bd24b98e9c525e8da8fb5b` (`main` of SOPTIM/OpenCGMES)

## Motivation

The writer replaces `urn:uuid:` by `#_` in all resource references. In the header, this changes the
references to other models:

```xml
<!-- input -->
<md:Model.DependentOn rdf:resource="urn:uuid:3c0f1c1e-6f3d-4a55-8d0a-0a5b0f5a1c11"/>
<!-- output -->
<md:Model.DependentOn rdf:resource="#_3c0f1c1e-6f3d-4a55-8d0a-0a5b0f5a1c11"/>
```

`#_` is the short form for an object in the same document. The other models are not in the document, and
`rdf:about` of the header keeps the full IRI. A tool that compares the text of the two values does not find
the referenced model.

## Changes

- The writer writes all resource references in the header without a change.
- References between objects in the body, and in the difference containers, stay `#_`.
- Two new tests read and write a full model and a difference model with references to other models.

## API and compatibility

No API changes. The text of the output changes for headers with such references. The CIMXML parser reads
both forms as the same IRI, thus files that are already written stay readable.

## Tests

- Both new tests failed before the change.
- `mvn -f cimxml/pom.xml clean verify`: 83 tests, 0 failures (81 before).

## Open points

- The writer uses `String.replace` for the short form. For an IRI such as `urn:uuid:#1234`, which the parser
  makes from an `rdf:ID` without the leading `_`, the output is `#_#1234`, and the parser cannot read it.
  This branch does not change that.
