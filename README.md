# Pull requests for OpenCGMES

These are drafts. The branches are on the fork arne-bdt/OpenCGMES, and no pull request exists.

| Order | File | Branch | Commit |
| --- | --- | --- | --- |
| 1 | [difference-model-predecessor.md](difference-model-predecessor.md) | `difference-model-predecessor` | `1b0fb60` |
| 2 | [model-reference-iri.md](model-reference-iri.md) | `model-reference-iri` | `0be403c` |
| 3 | [jena-6.4.md](jena-6.4.md) | `jena-6.4` | `56b54ce` |
| 4 | [dcat-dataset-header.md](dcat-dataset-header.md) | `dcat-dataset-header` | `69d222b` |
| 5 | [header-forms.md](header-forms.md) | `header-forms` | `81fab33` |
| 6 | [dx-prof.md](dx-prof.md) | `dx-prof` | `3a325a8` |

Each branch starts at `d0d925f7b9d8fab791bd24b98e9c525e8da8fb5b` (`main` of SOPTIM/OpenCGMES). `header-forms` starts at
`dcat-dataset-header`, and `dx-prof` starts at `header-forms`. The other branches do not depend on each other. Only
`model-reference-iri` and `dcat-dataset-header` have a merge conflict: both add the method
`toResourceReference` in `SerializerCimXmlStaxSr`. Keep the version of `model-reference-iri`, because
it includes the other one.

The branch `cimnemom-integration` (`ca03e8a`) merges the
six branches and sets the version `1.5.0-cimnemom.3`. [cimnemom](https://github.com/arne-bdt/cimnemom) uses this build from its directory `lib`. Do not make a pull request
from it.

Before you make the pull requests:

- The author of the commits is the noreply address of GitHub.
- The commit messages have a `Co-Authored-By` line, as other commits in OpenCGMES, and a
  `Claude-Session` line. Remove the second line if you do not want it in the pull requests.
