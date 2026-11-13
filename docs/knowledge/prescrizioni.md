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
