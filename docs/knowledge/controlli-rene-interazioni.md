# Controlli (rene, interazioni)

**Code paths**: `backend/src/main/java/com/medifarma/safety`

The safety checks run on a prescription before it is issued (`POST /api/safety/check { patientId, aics }`, shown in the warnings panel of *Nuova prescrizione*, `/prescrizioni/nuova`). `SafetyService` checks every pair of drugs against the interaction rules (by active ingredient, table `interaction_rules`, Flyway `V4__interactions.sql`) and adds the renal dose warnings computed from the patient's MediLab creatinine (eGFR CKD-EPI 2021, Flyway `V5__renal_rules.sql`). Warnings are sorted with the high (`ALTA`) ones first.

**Key files**:
- `SafetyController.java`: the `POST /api/safety/check` endpoint.
- `SafetyService.java`: runs the checks; `interactions()` compares each pair of drugs with every `InteractionRule`.
- `InteractionRule.java` / `InteractionRuleRepository.java`: an interaction between two active ingredients (`ingredientA`, `ingredientB`, severity, note).
- `RenalCheckService.java`, `RenalFunction.java`, `RenalCheck.java`: renal dose check and eGFR.
- `SafetyCheck.java`, `SafetyRequest.java`, `Warning.java`: request/response and warning types (`INTERAZIONE`, `RENE`, `INFO`; severities `ALTA`, `MEDIA`).

**People who know it**: Elisa Caruso (FAR-9, FAR-10), Valentina Rinaldi (FAR-11, FAR-13), Giorgio Esposito (FAR-15)

## Known issues

### FAR-10: Warfarin + ibuprofene interaction not reported
- **Type**: bug
- **Resolved**: 2026-06-30 by Elisa Caruso (commit `004b511`; Jira ticket closed 2026-11-07)
- **Symptom**: in *Nuova prescrizione* (`/prescrizioni/nuova`), a prescription with Ibuprofene added before Warfarin showed no interaction warning. The same two drugs added in the other order (Warfarin first) gave the red (`ALTA`) warning. Found in testing (label `COLLAUDO`).
- **Search terms**: `Interazione`, `INTERAZIONE`, `ALTA`, `warfarin`, `ibuprofene`, `Nuova prescrizione`, `/prescrizioni/nuova`, `/api/safety/check`, `Rischio emorragico`, interaction warning missing, interaction not reported, warning depends on drug order, avviso interazione mancante, interazione non segnalata, nessun avviso
- **Root cause**: `InteractionRule.matches(first, second)` only compared `(ingredientA, ingredientB)` with `(first, second)` and not the reversed pair, so a rule stored as `warfarin` / `ibuprofene` only matched when warfarin came first in the prescription (`SafetyService.interactions()` passes the drugs in prescription order). (**confirmed**: comment by Elisa Caruso on the ticket, 2026-11-07, and commit `004b511`)
- **Fix**: `InteractionRule.matches` now matches the rule in either order (`004b511`, `backend/src/main/java/com/medifarma/safety/InteractionRule.java`). `SafetyServiceTest.interactionsAreFoundInEitherOrder` now also checks Ibuprofene + Warfarin + Ramipril (expects one `ALTA` and one `MEDIA` warning).
- **How to verify**: run `SafetyServiceTest` in `backend`; or in *Nuova prescrizione* add Ibuprofene first and then Warfarin: the warnings panel must show the `ALTA` interaction "Rischio emorragico". The same holds for every rule in `interaction_rules` (e.g. Ibuprofene before Ramipril gives the `MEDIA` warning).
- **Prevent recurrence**: none stated in the ticket. **Assumed**: any new code that looks up `interaction_rules` directly (e.g. a query instead of `matches`) must also be order-independent, since rules are stored only once per pair.
- **Related**: FAR-9 (introduced the interaction check and `InteractionRule`, commit `7f42a9f`)
