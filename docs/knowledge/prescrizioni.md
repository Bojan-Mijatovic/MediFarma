# Prescrizioni

Code paths:
- `frontend/src/app/features/prescriptions` (screens `/prescrizioni` and `/prescrizioni/nuova`)
- `backend/src/main/java/com/medifarma/prescription` (prescription API; assumed part of this component from its name)

The Prescrizioni screens list the prescriptions with their date, patient, drugs, eGFR and status (filterable by status), and let the user write a new prescription for a MediAgenda patient through the shared patient picker. The new prescription form shows the safety warnings (interactions, renal dose check with the MediLab creatinine) in a warnings panel before saving.

**Key files**:
- `frontend/src/app/features/prescriptions/prescription-list.component.ts`: the Prescrizioni list (route `/prescrizioni`), including the date column
- `frontend/src/app/features/prescriptions/prescription-form.component.ts`: the Nuova prescrizione form (route `/prescrizioni/nuova`)
- `frontend/src/app/features/prescriptions/prescription-api.service.ts`: HTTP calls to the prescription backend
- `frontend/src/app/features/prescriptions/warnings/warnings-panel.component.ts`: the safety warnings panel of the form

**People who know it**: Simone Galli (FAR-4, FAR-8, FAR-12), Elisa Caruso (FAR-3, FAR-9), Valentina Rinaldi (FAR-11)

## Known issues

### FAR-12: Warning of a removed drug stays, EMETTI disabled
- **Type**: bug
- **Resolved**: 2026-08-05 by Simone Galli (commit ec3530d; ticket closed 2026-11-07)
- **Symptom**: in the Nuova prescrizione form (`/prescrizioni/nuova`), after clicking **Rimuovi** on a drug, its warnings stayed in the warnings panel. Example from the ticket: Ibuprofene was removed because of its interaction with Warfarin, but the red `ALTA` "Interazione" warning stayed and **EMETTI** stayed disabled, so the prescription could not be issued. Found in testing (label `COLLAUDO`).
- **Search terms**: `EMETTI`, `EMETTI disabilitato`, `EMETTI disabled`, `Rimuovi`, `Nuova prescrizione`, `/prescrizioni/nuova`, `Interazione`, `ALTA`, `avviso resta dopo Rimuovi`, `avviso del farmaco rimosso`, `non posso emettere la prescrizione`, `warning stays after removing drug`, `stale warning`, `cannot issue prescription`, `warnings panel not updated`, `warfarin`, `ibuprofene`, `runCheck`, `remove()`
- **Root cause**: `remove(row)` in `prescription-form.component.ts` removed the row from `items` but did not call `runCheck()`, unlike `add()`. The last safety check result (`check()`) still held the warnings of the removed drug, and `canIssue()` keeps EMETTI disabled while that result contains an `ALTA` warning that is not acknowledged. **Confirmed**: commit ec3530d and the comment by Simone Galli on the ticket ("remove() did not run the checks again. It does now, like add().").
- **Fix**: `remove(row: Row)` in `frontend/src/app/features/prescriptions/prescription-form.component.ts` now calls `this.runCheck()` after removing the row, so the warnings are requested again from `POST /api/safety/check` for the remaining drugs (and cleared when no drug is left) (commit ec3530d).
- **How to verify**: open `/prescrizioni/nuova`, choose a patient and a prescriber, add Warfarin and Ibuprofene: the `ALTA` "Interazione" warning appears and EMETTI is disabled. Click Rimuovi on Ibuprofene: the warning disappears and EMETTI is enabled.
- **Prevent recurrence**: none mentioned in the ticket or the commit. Assumed: every change to the drug list (add, remove, and any future edit of a row that affects the check) must call `runCheck()`; a browser test of Rimuovi followed by the warnings panel and EMETTI state would catch it. Note that `runCheck()` also resets the acknowledgement of `ALTA` warnings, so after a removal the prescriber must acknowledge any remaining `ALTA` warning again (from the code, `acknowledged = false` in `runCheck()`).
- **Related**: FAR-8 (same `remove()` method, Rimuovi removed the wrong drug, commit f667c5a); FAR-9 (introduced the interaction warnings and the acknowledgement of `ALTA` warnings); FAR-10 (warfarin + ibuprofene interaction, see [Controlli (rene, interazioni)](controlli-rene-interazioni.md#far-10-interaction-warfarin--ibuprofene-not-reported))

### FAR-8: Rimuovi in Nuova prescrizione removes another drug
- **Type**: bug
- **Resolved**: 2026-06-03 by Simone Galli (commit f667c5a; ticket closed 2026-11-07)
- **Symptom**: in the Nuova prescrizione form (`/prescrizioni/nuova`), clicking **Rimuovi** on a drug row removed a different drug. Example from the ticket: after adding Warfarin, Ibuprofene and Paracetamolo, Rimuovi on Ibuprofene made Warfarin disappear.
- **Search terms**: `Rimuovi`, `Nuova prescrizione`, `/prescrizioni/nuova`, `Farmaco`, `items-table`, `remove drug removes wrong row`, `wrong drug removed`, `Rimuovi removes another drug`, `rimuove il farmaco sbagliato`, `sparisce un altro farmaco`, `remove(index)`, `sorted rows index`
- **Root cause**: the drug table shows the rows sorted by drug name (`rows = computed(() => [...items()].sort(... localeCompare ...))`), but the Rimuovi button passed the row's `$index` in that sorted list to `remove(index)`, which filtered the unsorted `items` list (in the order the drugs were added) by position. So the drug at the same position in the insertion order was removed instead. **Confirmed**: commit f667c5a and the comment by Simone Galli on the ticket ("The rows are shown sorted by name, but remove() used the index of the unsorted list. Rows are removed by their id now.").
- **Fix**: in `frontend/src/app/features/prescriptions/prescription-form.component.ts` the button calls `remove(row)` and `remove(row: Row)` filters `items` by `rowId` instead of by index; the unused `let i = $index` was dropped from the `@for` (commit f667c5a).
- **How to verify**: open `/prescrizioni/nuova`, add Warfarin, Ibuprofene and Paracetamolo in that order, click Rimuovi on Ibuprofene: only Ibuprofene disappears and Paracetamolo and Warfarin stay, each with its dose, frequency, days and packs unchanged.
- **Prevent recurrence**: none mentioned in the ticket or the commit. Assumed: whenever a template shows a derived (sorted or filtered) view of a list, act on rows by a stable id (`rowId`), never by `$index`; a browser test of Rimuovi with more than one drug would catch it.
- **Related**: FAR-12 (warnings not re-checked after Rimuovi, fixed later in the same `remove()`, commit ec3530d); FAR-3 (introduced the form, commit 003dbc1)

### FAR-4: Prescrizioni list shows dates month first
- **Type**: bug
- **Resolved**: 2026-04-15 by Simone Galli (commit a4c61f7; ticket closed 2026-11-07)
- **Symptom**: in the Prescrizioni list (`/prescrizioni`), the Data column showed dates in US order: a prescription written on 6 November 2026 showed as `11/06/2026` instead of `06/11/2026`, as Italian users read it.
- **Search terms**: `11/06/2026`, `Data`, `Prescrizioni`, `/prescrizioni`, `date month first`, `wrong date format`, `MM/dd/yyyy`, `dd/MM/yyyy`, `DatePipe`, `date invertite`, `data sbagliata`, `formato data`, `giorno e mese invertiti`
- **Root cause**: the Angular `DatePipe` in the list template used the pattern `'MM/dd/yyyy HH:mm'` (month before day). **Confirmed**: commit a4c61f7 and the comment by Simone Galli on the ticket ("The DatePipe pattern was MM/dd/yyyy; now dd/MM/yyyy HH:mm").
- **Fix**: the pattern of `p.issuedAt | date` in `frontend/src/app/features/prescriptions/prescription-list.component.ts` was changed to `'dd/MM/yyyy HH:mm'` (commit a4c61f7).
- **How to verify**: open `/prescrizioni` with a prescription issued on a day of the month 12 or lower (e.g. 6 November): the Data column shows `06/11/2026 HH:mm`, day first.
- **Prevent recurrence**: none mentioned in the ticket or the commit. Assumed: the other date pipes in the frontend (Erogazione, Magazzino, warnings panel, patient picker) already use `dd/MM/yyyy`; a shared date format constant or a global `DATE_PIPE_DEFAULT_OPTIONS` / `it-IT` locale would keep new screens consistent.
- **Related**: FAR-3 (introduced the Prescrizioni list, commit 003dbc1a)
