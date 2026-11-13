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
- `backend/src/test/java/com/medifarma/safety/SafetyServiceTest.java`: unit tests of the interaction check and of the renal check without a creatinine
- `backend/src/main/resources/db/migration/V4__interactions.sql`: `interaction_rules` table with the seed rules (warfarin + ibuprofene, warfarin + acido acetilsalicilico, ramipril + ibuprofene, digossina + amoxicillina)

**People who know it**: Elisa Caruso (FAR-9, FAR-10), Valentina Rinaldi (FAR-11, FAR-13), Giorgio Esposito (FAR-15)

## Known issues

### FAR-15: Errore 500 in Nuova prescrizione without a creatinine
- **Type**: bug
- **Resolved**: 2026-09-02 by Giorgio Esposito (commit a3f51c2; ticket closed 2026-11-07)
- **Symptom**: in Nuova prescrizione (`/prescrizioni/nuova`), for a patient who has never had a blood test in MediLab (no validated creatinine), the warnings panel showed "Errore 500" and nothing could be prescribed for that patient. Patients with a creatinine were not affected. Found in testing (label `COLLAUDO`, priority Highest).
- **Search terms**: `Errore 500`, `error 500`, `500 Internal Server Error`, `NoSuchElementException`, `No value present`, `Optional.get`, `/api/safety/check`, `Nuova prescrizione`, `/prescrizioni/nuova`, `pannello avvisi`, `warnings panel error`, `impossibile prescrivere`, `cannot prescribe`, `paziente senza creatinina`, `patient without creatinine`, `nessun esame del sangue`, `no blood test`, `Nessuna creatinina validata in MediLab`, `controllo renale non eseguito`, `Funzione renale non disponibile`, `MediLab`, `latestCreatinine`, `RenalCheckService`, `eGFR`
- **Root cause**: `RenalCheckService.check()` called `.get()` on the `Optional<LabValue>` returned by `MediLabClient.latestCreatinine()`, which is empty when MediLab has no validated creatinine for the patient. The exception made `POST /api/safety/check` fail with HTTP 500, so the warnings panel could not load (assumed: the exception was `NoSuchElementException`, the standard one for `Optional.get()` on an empty value). **Confirmed**: commit a3f51c2 ("The renal check called Optional.get() on an empty result: error 500") and the comment by Giorgio Esposito on the ticket ("RenalCheckService called .get() on an empty Optional").
- **Fix**: `backend/src/main/java/com/medifarma/safety/RenalCheckService.java` now checks whether the creatinine is present; when it is missing, the renal check is skipped and returns a `RenalCheck` with no creatinine and no eGFR, and one `INFO` warning "Nessuna creatinina validata in MediLab: controllo renale non eseguito." The interaction check still runs. New test `SafetyServiceTest.withoutACreatinineTheRenalCheckIsSkippedNotFailed` (test patient without a creatinine: eGFR null, a single `INFO` warning) (commit a3f51c2).
- **How to verify**: run `SafetyServiceTest`. In `/prescrizioni/nuova`, pick a patient with no creatinine in MediLab and add a drug: the warnings panel loads without "Errore 500", shows "Funzione renale non disponibile" and the `INFO` warning "Nessuna creatinina validata in MediLab: controllo renale non eseguito.", and the prescription can be issued.
- **Test**: `backend/src/test/java/com/medifarma/safety/SafetyServiceTest.java` (`withoutACreatinineTheRenalCheckIsSkippedNotFailed`)
- **Prevent recurrence**: the unit test now covers a patient without a creatinine (commit a3f51c2). Assumed: other callers of external-system lookups that return `Optional` (MediLab, MediAgenda) should handle the empty case instead of calling `.get()`.
- **Related**: FAR-11 (introduced the renal dose check and `RenalCheckService`, commit 73df228; linked to this ticket), FAR-13 (another renal check bug, different cause)

### FAR-13: Renal warnings for women with normal kidneys
- **Type**: bug
- **Resolved**: 2026-08-18 by Valentina Rinaldi (commit ffd12e9; ticket closed 2026-11-07)
- **Symptom**: in Nuova prescrizione (`/prescrizioni/nuova`), female patients with a normal MediLab creatinine got renal ("RENE") warnings such as "eGFR 52: ridurre la dose sotto 60" for Gabapentin. The ward computed an eGFR of 74 for the same patient with the regional calculator. Men were not affected. Found in testing (label `COLLAUDO`).
- **Search terms**: `RENE`, `ridurre la dose`, `controindicato sotto`, `eGFR`, `eGFR troppo basso`, `eGFR wrong for women`, `eGFR sbagliato donne`, `avviso renale`, `renal warning`, `renal warning with normal creatinine`, `creatinina normale`, `CKD-EPI`, `CKD-EPI 2021`, `kappa 0.7`, `alpha -0.241`, `sex F`, `sesso F`, `Gabapentin`, `Nuova prescrizione`, `/prescrizioni/nuova`, `/api/safety/check`, `RenalFunction.egfr`, `MediLab creatinine`
- **Root cause**: `RenalFunction.egfr()` used the male CKD-EPI 2021 constants (κ = 0.9, α = -0.302) for every patient; for women only the 1.012 factor was applied, not κ = 0.7 and α = -0.241. The eGFR of women was therefore too low, and drugs with a renal rule (`renal_reduce_below` / `renal_avoid_below`, Flyway V5) raised warnings for healthy kidneys. **Confirmed**: commit ffd12e9 and the comment by Valentina Rinaldi on the ticket ("RenalFunction used κ = 0.9 and α = -0.302 for everyone; the female constants (0.7, -0.241) are applied now").
- **Fix**: `backend/src/main/java/com/medifarma/safety/RenalFunction.java` now picks κ = 0.7 / α = -0.241 when the sex is `"F"` (0.9 / -0.302 otherwise). `RenalFunctionTest.ckdEpi2021ForAManAndAWoman` adds reference values for women: creatinine 1.0 mg/dL, age 50 → 69; creatinine 0.7 mg/dL, age 40 → 112 (commit ffd12e9).
- **How to verify**: run `RenalFunctionTest` (`egfr(1.0, 50, "F")` = 69, `egfr(1.0, 50, "M")` = 92). In `/prescrizioni/nuova`, for a female patient with a normal creatinine, the eGFR shown matches a standard CKD-EPI 2021 calculator and Gabapentin raises no "ridurre la dose" warning.
- **Test**: `backend/src/test/java/com/medifarma/safety/RenalFunctionTest.java`
- **Prevent recurrence**: reference values for both sexes are now in `RenalFunctionTest` (commit ffd12e9). The ticket comment notes the same lesson as LAB-8 in MediLab: the sex comes as `"F"`. Assumed: any other code that branches on the patient's sex should be tested with `"F"` values as well.
- **Related**: FAR-11 (introduced the renal dose check and `RenalFunction`, commit 73df228), LAB-8 (MediLab, same kind of sex-dependent bug, per the ticket comment)

### FAR-10: Interaction warfarin + ibuprofene not reported
- **Type**: bug
- **Resolved**: 2026-06-30 by Elisa Caruso (commit 004b511; ticket closed 2026-11-07)
- **Symptom**: in Nuova prescrizione (`/prescrizioni/nuova`), a prescription with Ibuprofene added first and Warfarin second showed no interaction warning. The same two drugs added in the other order (Warfarin first) showed the red `ALTA` "Interazione" warning. Found in testing (label `COLLAUDO`).
- **Search terms**: `Interazione`, `INTERAZIONE`, `ALTA`, `avviso interazione mancante`, `interazione non segnalata`, `Nessun avviso`, `warfarin`, `ibuprofene`, `Warfarin + Ibuprofene`, `Rischio emorragico`, `Nuova prescrizione`, `/prescrizioni/nuova`, `/api/safety/check`, `interaction warning missing`, `interaction not reported`, `warning depends on drug order`, `drug order`, `ordine dei farmaci`, `InteractionRule.matches`
- **Root cause**: `InteractionRule.matches(first, second)` only compared `ingredient_a` with the first drug and `ingredient_b` with the second, not the reverse pair. `SafetyService.interactions()` passes each pair in the order the drugs are in the prescription, so a rule stored as `warfarin` / `ibuprofene` was found only when Warfarin came before Ibuprofene. **Confirmed**: commit 004b511 and the comment by Elisa Caruso on the ticket ("InteractionRule.matches only compared (a, b), not (b, a). Fixed, test with both orders.").
- **Fix**: `matches()` in `backend/src/main/java/com/medifarma/safety/InteractionRule.java` now accepts the two ingredients in either order; `SafetyServiceTest.interactionsAreFoundInEitherOrder` also checks Ibuprofene, Warfarin, Ramipril (expects `ALTA` and `MEDIA`) (commit 004b511).
- **How to verify**: in `/prescrizioni/nuova`, add Ibuprofene first and then Warfarin: the warnings panel shows the `ALTA` "Interazione" warning for the two drugs (names in prescription order, note "Rischio emorragico: evitare i FANS con gli anticoagulanti orali"), the same as with Warfarin first. Adding Ramipril after Ibuprofene also shows the `MEDIA` interaction. Or run `SafetyServiceTest`.
- **Test**: `backend/src/test/java/com/medifarma/safety/SafetyServiceTest.java`
- **Prevent recurrence**: the unit test now covers both orders (commit 004b511). Assumed: any new rule-matching code (e.g. new rule types) must be symmetric, or the rules must be stored in both orders.
- **Related**: FAR-9 (introduced the interaction check and `InteractionRule`, commit 7f42a9f)
