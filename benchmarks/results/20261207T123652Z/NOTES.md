# Notes for run 20261207T123652Z

- **Code:** commit `2e27498`, with 0 uncommitted files. us-east-1, `java21`, x86_64, X-Ray active.
- **Results:** every cell has 100 successful invocations and 0 errors.
- **Checks:** p50 values recomputed from `raw/*.csv` match `results.md` (Logs Insights) within 5 ms.

## Comparison with run 20261003T124019Z (commit `d1fe0b6`)

Between the two commits, the changes that affect the deployed JAR are:

- The DynamoDB and S3 clients set the Region from `AWS_REGION` and use the URL connection
  HTTP client (`LambdaClientConfig`), following "Reduce SDK startup time for AWS Lambda".
- The Apache and Netty HTTP clients are excluded from the deployment package. The fat JAR
  shrank from 24.1 MB to 17.5 MB.
- Controllers throw `NotFoundException` for missing products, mapped to 404.

The `plain` baseline uses the same client configuration classes, so it received the same
changes.

| Variant (512 MB, p50 ms) | Init, run 2 | Init, run 3 | Init + first invoke, run 2 | run 3 |
|---|---|---|---|---|
| minimal | 517 | 522 | 842 | 854 |
| plain | 1,908 | 1,711 | 4,754 | 4,508 |
| sample | 1,941 | 1,740 | 4,816 | 4,499 |
| primed | 2,625 | 2,423 | 3,255 | 2,986 |
| snapstart (restore) | 726 | 670 | 1,786 | 1,672 |

Initialization of the variants with SDK clients dropped by about 200 ms (about 10%), and
Init + first invoke by 5–8%. `minimal`, which creates no SDK clients, didn't change beyond
run-to-run variation.

The dispatcher + Dagger overhead over the plain handler is 29 ms of Init at 512 MB and
38 ms at 1024 MB, or about 2% of median Init. `sample` was also slower than `plain` on Init
in both earlier runs, so treat this as a small, consistent cost rather than noise. For
Init + first invoke, the difference is -9 ms and +13 ms, with no consistent direction.
