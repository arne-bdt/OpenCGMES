# feat(cimxml): read and write dcat:Dataset headers

- Branch: `dcat-dataset-header`, commit `69d222b`
- Base: `d0d925f7b9d8fab791bd24b98e9c525e8da8fb5b` (`main` of SOPTIM/OpenCGMES)

## Motivation

The ENTSO-E metadata specification for datasets replaces the header of IEC 61970-552. The network code
profiles use `dcat:Dataset` in place of `md:FullModel`, and `dcatcim:DifferenceSet` in place of
`dm:DifferenceModel`. OpenCGMES did not recognise these headers. Header and content came into the default
graph, `isFullModel()` was false, and `getModelHeader()` threw an exception. The writer rejected these datasets.

## Changes

| IEC 61970-552 | Dataset header | Access |
| --- | --- | --- |
| `md:FullModel` | `dcat:Dataset` | `isFullModel()` |
| `dm:DifferenceModel` | `dcatcim:DifferenceSet` | `isDifferenceModel()` |
| `md:Model.profile` | `dcterms:conformsTo` | `getProfiles()` |
| `md:Model.Supersedes` | `dcat:previousVersion`, `dcterms:replaces` | `getSupersedes()` |
| `md:Model.DependentOn` | `dcterms:requires` | `getDependentOn()` |

- **Parser**: a `dcat:Dataset` or `dcatcim:DifferenceSet` is the header if it is the first element. The parser fills
  the same graphs, with the same graph names, as for the IEC header.
- **Profiles**: `dcterms:conformsTo` also names specifications that are not profiles, for example the namespace of
  a vocabulary. The parser and the writer use the entries that are in the `CimProfileRegistry`.
- **Writer**: keeps the kind of header. It writes the IRIs of other datasets without a change, and `rdf:datatype` in
  the dataset header, because no profile gives these datatypes. It now writes `xml:lang` everywhere; before, the
  language was lost.
- **Bug in the parser**: a header property after a difference container came into the graph of that container.
  This also occurred for `dm:DifferenceModel`. The property now stays in the header.
- **cimxml-cli**: `cimxml2jsonld` still rejects these files with the same message.
- **Documentation**: `compliance.md`, `overview.md` and `architecture.md`.

## API and compatibility

New: `CimModelHeader.isDcatHeader()`, `CimProfileRegistry.retainRegisteredProfileIris(Set<Node>)` (a default method),
and constants in `CimHeaderVocabulary`. No signature changes.

- Documents with an IEC header give the same result, except for the corrected bug and `xml:lang`.
- A document that starts with `dcat:Dataset` now has `isFullModel() == true`, and its header is no longer in the
  default graph. Code that searched the header there must use `getModelHeader()`.
- `getProfiles()` of a dataset header returns all values of `dcterms:conformsTo`, some of them as literals.

## Tests

- 12 new tests in `cimxml` and 1 in `cimxml-cli`.
- `mvn clean verify` in `cimxml`: 93 tests, 0 failures (81 before); `cimxml-cli`: 83 tests, 0 failures (82 before).
  `cimvocabcheck` core, CLI and LSP: 509, 37 and 226 tests, 0 failures. All with Jena 6.2.0.
- Read, write and read again for the 160 instance files of ENTSO-E ReliCapGrid (branch
  `cgmes-3.0_ncp-2.5_tc-2.1`, commit `e86443a`), without a profile registry. The header graph and the body
  must be equal, with language and datatype:

| Files | Result |
| --- | --- |
| 98 | `dcat:Dataset`, equal after the round trip |
| 48 | `md:FullModel`, equal after the round trip |
| 1 | `dcat:Dataset`, read correctly, but the output cannot be read (1) |
| 12 | no `cim` prefix: read as plain RDF/XML, no header, not written (2) |
| 1 | no `cim` prefix, and relative IRIs: cannot be read (2) |

1. `Svedala_AS.xml` has an `rdf:ID` without the leading `_`. See the open point in `model-reference-iri.md`.
2. 11 of these 13 files have a `dcat:Dataset`. The other two have no header.

ReliCapGrid has no instance file with a difference set. Its documentation has one example, which is not
well-formed. A corrected copy, with empty difference containers, was equal after the round trip.

## Open points

- **Files without the `cim` prefix.** The library uses this prefix to recognise CIMXML. Do you want to recognise a
  `dcat:Dataset` header also without it?
- **Datatypes in the header.** The values stay strings if the file gives no `rdf:datatype`. The profile
  `DatasetMetadata` has the datatypes, but `CimProfile18` does not treat it as a header profile, and
  `cimvocabcheck` uses it as a normal profile.
- **Profile IRIs.** The instance files name `https://ap.cim4.eu/<profile>/<version>`. The version IRIs of the 18 RDFS
  files for the network code profiles (library v1.1.1) start with `https://ap-voc.cim4.eu/`. Thus the registry does
  not find these profiles, and the body has no datatypes from them. How do you want to connect the two IRIs?
- **Dependencies.** Older examples map `md:Model.DependentOn` to `dcterms:references`. ReliCapGrid uses
  `dcterms:requires`, and only this property is used here.
- **Old namespace.** One file uses `http://purl.org/dc/terms/#` for `dcterms`. Its header is recognised, but it has no
  profiles and no dependencies.
- **Mixed headers.** For an `md:FullModel` with additional `dcterms` properties, only the `md` properties are used.
- `differenceModelToFullModel` needs the correction in `difference-model-predecessor`. With both branches, a
  `dcatcim:DifferenceSet` was applied correctly.
