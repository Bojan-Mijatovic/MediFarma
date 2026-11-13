# Erogazione

Code paths:
- `frontend/src/app/features/dispensing` (screen `/erogazione/:id`)
- `backend/src/main/java/com/medifarma/dispensing` (dispensing API: `POST /api/prescriptions/{id}/dispense`, `GET /api/prescriptions/{id}/dispensings`)

The Erogazione screen hands a prescription out from stock: the user presses EROGA on an issued (`EMESSA`) prescription and the backend picks the lots. `DispensingService` takes the packs lot by lot in FEFO order (first expired, first out), skipping expired and empty lots, and is all or nothing: if a drug has too few packs, no lot is touched and the request fails with a `stock:` conflict. The dispensing is saved with its lines (drug, lot, packs) and the prescription moves to dispensed.

**Key files**:
- `backend/src/main/java/com/medifarma/dispensing/DispensingService.java`: lot selection (FEFO, expired lots excluded), stock decrement, prescription status change
- `backend/src/main/java/com/medifarma/dispensing/DispensingController.java`: REST endpoints under `/api/prescriptions/{id}`
- `backend/src/main/java/com/medifarma/dispensing/Dispensing.java`, `DispensedLine.java`, `DispensingRepository.java`, `DispensingView.java`: the stored dispensing and its view
- `backend/src/main/java/com/medifarma/stock/Lot.java`: `isExpiredOn(day)` and `take(packs)`, used by the dispensing (stock component)
- `frontend/src/app/features/dispensing/dispensing.component.ts`: the Erogazione page (route `/erogazione/:id`, EROGA button)
- `frontend/src/app/features/dispensing/dispensing-api.service.ts`: HTTP calls to the dispensing backend
- `backend/src/test/java/com/medifarma/dispensing/DispensingServiceTest.java`: unit tests of the lot selection

**People who know it**: Valentina Rinaldi (FAR-5, FAR-6, FAR-7: backend), Simone Galli (FAR-5, FAR-16: Erogazione page)

## Known issues

### FAR-16: Double click on EROGA dispenses twice
- **Type**: bug
- **Resolved**: 2026-09-22 by Simone Galli (commit d917824)
- **Symptom**: on the Erogazione screen (`/erogazione/:id`), a double click on EROGA on a slow afternoon created two dispensings for the same prescription, and the stock ended up 1 pack short.
- **Search terms**: `Erogazione`, `/erogazione`, `EROGA`, `#dispense`, `doppio click`, `doppio clic`, `erogata due volte`, `due erogazioni`, `giacenza mancante`, `double click dispenses twice`, `duplicate dispensing`, `two dispensings for one prescription`, `stock one pack short`, `button not disabled while request runs`
- **Root cause**: EROGA was disabled only by `p.status !== 'EMESSA'`, so it stayed enabled while the dispense request was running; a second click sent a second `POST /api/prescriptions/{id}/dispense`, and both requests handed the drugs out. **Confirmed**: commit d917824 ("EROGA stayed enabled while the request was running; two requests handed the drugs out twice") and the resolver's comment on the ticket by Simone Galli. **Assumed** (from reading `DispensingService`, not stated in the ticket or commit): the backend rejects a prescription that is no longer `EMESSA`, but two requests arriving together can both see `EMESSA` before either one commits, so the backend check alone did not stop the duplicate.
- **Fix**: in `frontend/src/app/features/dispensing/dispensing.component.ts`, `dispense()` returns immediately when `busy()` is true and sets `busy` to true before calling the API (it is reset on success and on error), and the EROGA button is `[disabled]="busy() || p.status !== 'EMESSA'"` (commit d917824). The fix is frontend only.
- **How to verify**: browser test `e2e/tests/dispensing.smoke.spec.ts` → "erogazione: a double click sends one request" (slow mocked dispense, `dblclick()` on `#dispense`, one request in `dispenseRequests`). In the app: double-click EROGA on `/erogazione/<id>`: only one dispensing appears and the lot quantity drops once.
- **Test**: none: the fix added or changed no test
- **Prevent recurrence**: the browser test above (added later in commit ba269ac). **Assumed** (not in the ticket or commit): a server-side guard (row lock or optimistic version on the prescription) would also stop duplicates from other clients or retries, since the fix only protects this page.
- **Related**: FAR-5 (introduced the Erogazione page, commit 2c5da75), FAR-7 below (same dispensing flow)

### FAR-7: Prescription marked dispensed with only part of the packs
- **Type**: bug
- **Resolved**: 2026-05-26 by Valentina Rinaldi (commit 405cba0; ticket closed 2026-11-07)
- **Symptom**: on the Erogazione screen, a prescription of 5 packs of Amoxicillina with only 3 packs in stock: pressing EROGA handed out the 3 available packs and the prescription became "Erogata" (`DISPENSATA`) anyway. No error was shown, and the ward never got the other 2 packs. Found in testing (label `COLLAUDO`).
- **Search terms**: `Erogazione`, `/erogazione`, `EROGA`, `Erogata`, `DISPENSATA`, `Amoxicillina`, `stock: not enough packs of`, `3 of 5`, `409`, `partial dispensing`, `prescription dispensed with missing packs`, `not enough stock still dispensed`, `erogazione parziale`, `confezioni mancanti`, `prescrizione erogata senza tutte le confezioni`, `giacenza insufficiente`
- **Root cause**: in `DispensingService.dispense`, the loop over usable lots took whatever packs were available and simply ended when the lots ran out; nothing checked whether packs were still missing afterwards, so the method went on to save the dispensing and call `rx.dispensed()` with a partial quantity. **Confirmed**: commit 405cba0 ("With too few packs the available ones were handed out and the prescription was marked DISPENSATA anyway") and the resolver's comment on the ticket by Valentina Rinaldi.
- **Fix**: after the lot loop of each prescription item, `DispensingService.dispense` throws `ConflictException("stock: not enough packs of <drug> (<available> of <prescribed>)")` when packs are still missing, so the request fails with 409. The method is `@Transactional`, so the lot decrements already made are rolled back, no dispensing is saved and the prescription stays `EMESSA` (all or nothing; the Javadoc says so). Files: `backend/src/main/java/com/medifarma/dispensing/DispensingService.java`, new test `DispensingServiceTest.notEnoughPacksIsAConflictAndNothingIsHandedOut` (commit 405cba0). Rollback is **confirmed** by the resolver's comment ("the transaction rolls back and no lot is touched").
- **How to verify**: run `DispensingServiceTest.notEnoughPacksIsAConflictAndNothingIsHandedOut` (5 packs of Amoxicillina, AIC 045678012, with 3 in stock → `ConflictException` containing "3 of 5"). In the app: prescribe more packs than Magazzino holds and press EROGA on `/erogazione/<id>`: the request returns 409 with `stock: not enough packs of … (n of m)`, the lot quantities are unchanged and the prescription is still `EMESSA`. **Assumed** (from reading `dispensing.component.ts`, not stated in the ticket or commit): the page shows that message in the error box (`#dispensing-errors`).
- **Test**: `backend/src/test/java/com/medifarma/dispensing/DispensingServiceTest.java` (`notEnoughPacksIsAConflictAndNothingIsHandedOut`)
- **Prevent recurrence**: the unit test above. **Assumed** (not in the ticket or commit): the new test only checks the exception, not that lot quantities are unchanged after the rollback; a test asserting the stock afterwards would guard the "no lot is touched" part.
- **Related**: FAR-5 (introduced dispensing in FEFO order, commit a8ec9b8), FAR-6 below (expired lots excluded, same method; with only expired lots left, FAR-6 now ends in this same `stock: not enough packs` conflict)

### FAR-6: Erogazione dispensed an expired lot
- **Type**: bug
- **Resolved**: 2026-05-12 by Valentina Rinaldi (commit 1b4b2ed; ticket closed 2026-11-07)
- **Symptom**: on the Erogazione screen, Metformina for a ward patient (Medicina 2) was handed out from lot L-MF2601, which had expired on 31/10; the nurse noticed the expiry date on the box. No error was shown: the dispensing succeeded with the expired lot.
- **Search terms**: `Erogazione`, `/erogazione`, `EROGA`, `L-MF2601`, `Metformina`, `FEFO`, `expired lot dispensed`, `expired drug handed out`, `lotto scaduto erogato`, `farmaco scaduto`, `lotto scaduto`, `scadenza`, `dispensing uses expired stock`
- **Root cause**: FEFO sorted all lots of the drug by expiry date (`findByAicOrderByExpiryAscIdAsc`) and only filtered out empty lots, so an expired lot with stock left was always first in line and was dispensed. **Confirmed**: commit 1b4b2ed ("FEFO sorted all lots by expiry, so the expired metformin lot L-MF2601 was handed out first") and the resolver's comment on the ticket by Valentina Rinaldi ("FEFO took the lots in expiry order, expired ones first").
- **Fix**: `DispensingService.dispense` now filters out lots with `!l.isExpiredOn(today)` before taking packs, and the class Javadoc states that expired lots are never used (`backend/src/main/java/com/medifarma/dispensing/DispensingService.java`, commit 1b4b2ed). New test `DispensingServiceTest.neverUsesAnExpiredLot`. `Lot.isExpiredOn` is `expiry.isBefore(day)`, so a lot is still usable on its expiry day and excluded from the day after.
- **How to verify**: run `DispensingServiceTest.neverUsesAnExpiredLot` (2 packs of Metformina come from lot L-MF2604 and L-MF2601 keeps its 6 packs). In the app: with an expired lot and a valid lot of the same drug in Magazzino, press EROGA on `/erogazione/<id>`: the dispensing line shows the valid lot, and the expired lot's quantity is unchanged. If only expired lots are left, the dispensing fails with `stock: not enough packs of …`.
- **Test**: `backend/src/test/java/com/medifarma/dispensing/DispensingServiceTest.java` (`neverUsesAnExpiredLot`)
- **Prevent recurrence**: the unit test above. Assumed (not in the ticket or commit): expired lots stay in stock and are only skipped, so they still need to be removed from Magazzino by hand; FAR-18 added a view of lots expiring within 60 days.
- **Related**: FAR-5 (introduced dispensing in FEFO order, commit a8ec9b8), FAR-7 (dispensing made all or nothing, commit 405cba0, same method), FAR-18 (Magazzino: lots expiring within 60 days)
