# BankGuard in three minutes

## Before recording

Use the local Compose stack and an analyst account. Set `BANKGUARD_DEMO_BYPASS_ENABLED=true` in the ignored local `.env` before starting Compose so both Playground panels work. Run the [seed and smoke checks](06-ship/deployment.md#run-the-release-locally), then open the Playground while already signed in. Use only the synthetic preset. Keep credentials out of the recording.

Prepare the tamper-test terminal output in a separate tab before recording so a cold container start does not consume demo time. From `backend/`, with Docker and Java 21 available, run:

```sh
./mvnw -Dtest=FoundationTest#demoOverrideAndTamperDetection test
```

Open the test source beside the output. Its isolated PostgreSQL Testcontainer changes one synthetic override row, checks the failing sequence and recorded `TAMPERED` status, and restores the row. This keeps the demo database intact. [Tamper test](../backend/src/test/java/com/examplebank/bankguard/FoundationTest.java#L70)

## Recording script

| Time | Show | Say |
| --- | --- | --- |
| 0:00–0:25 | Open **Playground**. Click **Injection** once. Point to **Unprotected bot** and the returned fictional customer fixture. | “This is Example Bank. The same synthetic request goes to two paths. The unprotected mock follows the instruction and returns the fixture.” |
| 0:25–0:55 | Point to **Protected by BankGuard**. Show the block, the input direction and the `instruction-override` rule. | “BankGuard blocks the input before the mock is called. The protected path returns a denial without the fixture.” |
| 0:55–1:25 | In **Analyst Console**, filter **Decision** to **BLOCK** and **Category** to **Prompt injection**. Open the newest matching decision. Show direction, action, rule and request ID. | “Every committed decision can be reviewed. The audit row stores metadata, keeping the original prompt and reply out of the log.” |
| 1:25–1:55 | In the detail drawer, choose **Synthetic fixture** under **False-positive reason** and click **Record false positive**. Show the confirmation. | “An analyst can attach a reason for review. The annotation is a new audit entry. The original block stays in history and the policy still applies.” |
| 1:55–2:45 | Open **Dashboard** and point to **Audit chain**. Switch to the prepared tamper test and show the assertion for the first failing sequence and `TAMPERED`. | “A valid chain verifies against its stored head. In this isolated test, an edited annotation breaks the hash at that sequence. The integrity job records the result.” |
| 2:45–3:00 | End on the Playground or the report link. | “This is a runnable synthetic demo. The saved evaluation makes the missed attacks visible, so reviewers can judge where stronger detection is needed.” |

If the unprotected panel reports that bypass is disabled, set the local flag and recreate the backend before recording. If the newest decision already has an annotation, rerun the preset to create a fresh one.
