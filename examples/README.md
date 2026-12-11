# Examples

## Peppol BIS Billing 2026.11

`run-peppol-example.sh` measures the Peppol BIS Billing 3.0 Schematron (release 2026.11) on four example invoices with
the locally built command line client:

```shell
mvn install                              # in the root folder of the repository (JDK 21 or later)
examples/run-peppol-example.sh           # quick overview, about half a minute
examples/run-peppol-example.sh --full    # full measurement, several minutes
examples/run-peppol-example.sh --style schxslt2 --processor saxon   # further options of "schotspot run"
```

The result goes to `examples/results/` (not versioned): `peppol-quick.json` / `peppol-full.json` for comparisons
with `schotspot compare`, and the report `peppol-quick.md` / `peppol-full.md`. The script runs the client from a copy of
the JAR, so that a build in parallel (e.g. by the IDE) cannot change it during the run. Benchmarks on a desktop machine
are noisy; the report lists everything that makes the numbers less reliable.

Files in `peppol-bis-billing-2026.11/` (unchanged copies, not covered by the licence of this project):

| File | Content |
|---|---|
| `PEPPOL-EN16931-UBL.sch` | The Peppol rules of BIS Billing 3.0, release 2026.11 (self-contained, query binding `xslt2`) |
| `xml/base-example.xml` | Invoice, valid |
| `xml/base-creditnote-correction.xml` | Credit note, valid |
| `xml/Allowance-example.xml` | Invoice with allowances and charges, valid |
| `xml/vat-category-E.xml` | Invoice with VAT category E (exempt), valid |

Publisher: OpenPeppol, see the [release notes](https://docs.peppol.eu/poacc/billing/3.0/release-notes/) for the
upstream source and its terms. Copied from [phive-rules](https://github.com/phax/phive-rules) at commit
`6774c1831212596e6ba7809e829624a26ff9ea57`: `phive-rules-peppol/src/test/resources/external/rule-source/openpeppol/2026.11`
(Schematron) and `phive-rules-peppol/src/test/resources/external/test-files/openpeppol/2026.11/billing` (invoices).
