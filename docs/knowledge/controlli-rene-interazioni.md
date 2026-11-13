# Controlli (rene, interazioni)

Code paths:
- `backend/src/main/java/com/medifarma/safety` (safety checks API: `POST /api/safety/check`)
- `backend/src/main/resources/db/migration/V4__interactions.sql` (the interaction rules table and its seed rules)

The safety checks of a prescription, shown in the warnings panel of Nuova prescrizione (`/prescrizioni/nuova`, see [Prescrizioni](prescrizioni.md)) before the prescription is issued. `SafetyService` checks every pair of drugs against the interaction rules (by active ingredient, warning type `INTERAZIONE`, shown as "Interazione") and runs the renal dose check from the patient's latest MediLab creatinine (eGFR CKD-EPI, warning type `RENE`). Warnings of severity `ALTA` come first and must be acknowledged by the prescriber before the prescription can be issued; `MEDIA` and `INFO` are shown only.

**Key files**:
- `backend/src/main/java/com/medifarma/safety/SafetyService.java`: runs the checks; `interactions()` compares every pair of drugs with every rule
- `backend/src/main/java/com/medifarma/safety/InteractionRule.java`: one interaction rule (`ingredient_a`, `ingredient_b`, severity, note) and `matches(first, second)`
- `backend/src/main/java/com/medifarma/safety/InteractionRuleRepository.java`: reads the rules from `interaction_rules`
- `backend/src/main/java/com/medifarma/safety/RenalCheckService.java`, `RenalFunction.java`, `RenalCheck.java`: renal dose check from the MediLab creatinine
- `backend/src/main/java/com/medifarma/safety/Warning.java`: a warning (`RENE`, `INTERAZIONE`, `INFO`; `ALTA`, `MEDIA`)
- `backend/src/main/java/com/medifarma/safety/SafetyController.java`: `POST /api/safety/check { patientId, aics }`
- `backend/src/test/java/com/medifarma/safety/SafetyServiceTest.java`: unit tests of the interaction check
- `backend/src/main/resources/db/migration/V4__interactions.sql`: `interaction_rules` table with the seed rules (warfarin + ibuprofene, warfarin + acido acetilsalicilico, ramipril + ibuprofene, digossina + amoxicillina)

**People who know it**: Elisa Caruso (FAR-9, FAR-10), Valentina Rinaldi (FAR-11, FAR-13), Giorgio Esposito (FAR-15)

## Known issues

### FAR-10: Interaction warfarin + ibuprofene not reported
- **Type**: bug
- **Resolved**: 2026-06-30 by Elisa Caruso (commit 004b511; ticket closed 2026-11-07)
- **Symptom**: in Nuova prescrizione (`/prescrizioni/nuova`), a prescription with Ibuprofene added first and Warfarin second showed no interaction warning. The same two drugs added in the other order (Warfarin first) showed the red `ALTA` "Interazione" warning. Found in testing (label `COLLAUDO`).
- **Search terms**: `Interazione`, `INTERAZIONE`, `ALTA`, `avviso interazione mancante`, `interazione non segnalata`, `Nessun avviso`, `warfarin`, `ibuprofene`, `Warfarin + Ibuprofene`, `Rischio emorragico`, `Nuova prescrizione`, `/prescrizioni/nuova`, `/api/safety/check`, `interaction warning missing`, `interaction not reported`, `warning depends on drug order`, `drug order`, `ordine dei farmaci`, `InteractionRule.matches`
- **Root cause**: `InteractionRule.matches(first, second)` only compared `ingredient_a` with the first drug and `ingredient_b` with the second, not the reverse pair. `SafetyService.interactions()` passes each pair in the order the drugs are in the prescription, so a rule stored as `warfarin` / `ibuprofene` was found only when Warfarin came before Ibuprofene. **Confirmed**: commit 004b511 and the comment by Elisa Caruso on the ticket ("InteractionRule.matches only compared (a, b), not (b, a). Fixed, test with both orders.").
- **Fix**: `matches()` in `backend/src/main/java/com/medifarma/safety/InteractionRule.java` now accepts the two ingredients in either order; `SafetyServiceTest.interactionsAreFoundInEitherOrder` also checks Ibuprofene, Warfarin, Ramipril (expects `ALTA` and `MEDIA`) (commit 004b511).
- **How to verify**: in `/prescrizioni/nuova`, add Ibuprofene first and then Warfarin: the warnings panel shows the `ALTA` "Interazione" warning for the two drugs (names in prescription order, note "Rischio emorragico: evitare i FANS con gli anticoagulanti orali"), the same as with Warfarin first. Adding Ramipril after Ibuprofene also shows the `MEDIA` interaction. Or run `SafetyServiceTest`.
- **Prevent recurrence**: the unit test now covers both orders (commit 004b511). Assumed: any new rule-matching code (e.g. new rule types) must be symmetric, or the rules must be stored in both orders.
- **Related**: FAR-9 (introduced the interaction check and `InteractionRule`, commit 7f42a9f)
