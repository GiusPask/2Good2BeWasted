# Report di Validazione — 2Good2BeWasted (Gruppo 64)

- **Test eseguiti**: 24
- **Superati (PASS)**: 24
- **Falliti (FAIL)**: 0
- **Tasso di successo**: 100,0%

## Metriche RNF Misurate

- **RNF-01 (Latenza Solana, 100 tx Ed25519)**: media `6.79 ms`, p99 `12 ms`, max `12 ms`, throughput `137.17 tx/s` (soglia `< 2000 ms`)
- **RNF-03 (Computer Vision, 30 PNG reali)**: TP=`15`, FP=`0`, TN=`15`, FN=`0`, **FPR=`0.0%`** (soglia `<= 10%`), Precision=`100.0%`, Recall=`100.0%`

## Dettaglio Test

| ID | Categoria | Requisiti | Esito | Durata (ms) | Descrizione | Dettagli |
|---|---|---|---|---:|---|---|
| UT-01 | UNIT | RF-02, CU-04 | **PASS** | 13 | Parsing e validazione QR DPP (JSON e pipe-delimited) | Formati JSON/pipe validati e QR invalidi/fuori range rifiutati |
| UT-02 | UNIT | RF-20, CU-06 | **PASS** | 5 | Validazione questionario utente (completo vs incompleto) | Rilevati correttamente campi mancanti (3) e difetti dichiarati (2) |
| UT-03 | UNIT | RF-22, CU-08 | **PASS** | 5 | Validazione spedizione e codice tracking corriere | Validazione vettori e regex tracking verificata |
| UT-04 | UNIT | RF-05, RNF-07 | **PASS** | 8 | Formula IndiceRiparabilita su caso pesato standard | danno=0.30, salute=0.70, R=3.45 -> CLASSE_B -> LOOP_A |
| UT-05 | UNIT | RF-06, RF-09 | **PASS** | 0 | Confini di classe riparabilità (A/B/C/D/E) e Loop A/B | Tutti i 10 valori di confine e il routing A/B verificati |
| UT-06 | UNIT | RF-05, RF-09 | **PASS** | 0 | Regola critica Scheda Madre (gravità >= 0.80 => R = 1.00) | Con SCHEDA_MADRE=0.80 e indiceUE=5.00 -> R=1.00, CLASSE_E, LOOP_B |
| UT-07 | UNIT | CU-14 | **PASS** | 7 | Rifiuto associazione errata componenti-immagini (CU-14 2a) | Rilevati correttamente sia ordine invertito che lista incompleta |
| UT-08 | UNIT | RF-15, RF-19, CU-20 | **PASS** | 1 | SHA-256 e confronto byte-by-byte sensibile a 1 singolo bit | Hash originali identici OK; 1-bit flip rilevato |
| UT-09 | UNIT | RNF-04 | **PASS** | 52 | Firme Ed25519 valide vs forgiate | Verifica crittografica Ed25519 conforme |
| UT-10 | UNIT | RNF-06 | **PASS** | 0 | Derivazione deterministica PDA Solana (Base58) | PDA deterministico: 6SQzX5KxpsRiqQ... |
| UT-11 | UNIT | RF-01, CU-03 | **PASS** | 3 | Matrice permessi RBAC per tutti i 5 ruoli | RBAC isolato correttamente per tutti e 5 i ruoli |
| UT-12 | UNIT | RF-01 | **PASS** | 72 | Hashing password PBKDF2-HMAC-SHA256 con salt univoco | PBKDF2 salato verificato con successo |
| E2E-01 | E2E | RF-01..RF-22 | **PASS** | 442 | Ciclo completo Loop A (Ricondizionamento) CU-01 -> CU-20 | R=4.18, CLASSE_B, stato=COMPLETATO, integrità=100% |
| E2E-02 | E2E | RF-05..RF-19 | **PASS** | 164 | Ciclo completo Loop B (Scheda Madre critica -> Classe E -> Riciclo) | R=1.00 (regola critica), CLASSE_E, LOOP_B, stato=COMPLETATO |
| E2E-03 | E2E | RF-19, CU-20 | **PASS** | 30 | Tamper Detection: alterazione 1 bit certificato IPFS (CU-20 4a) | Manomissione 1-bit rilevata correttamente: badge=DOCUMENTO ALTERATO — Verifica Fallita! |
| E2E-04 | E2E | CU-03, CU-09, CU-10, CU-17 | **PASS** | 147 | Scenari alternativi: guasto HW, dati residui, HITL, cambio ruolo, esito negativo | Tutti i 5 scenari alternativi verificati con successo |
| E2E-05 | E2E | RF-03, RF-08, RF-12 | **PASS** | 38 | Persistenza e ricarica su disco (PostgreSQL, IPFS, Solana) | PostgreSQL JSONB, IPFS e Solana Ledger ricaricati con integrità 100% |
| RNF-01 | RNF | RNF-01 | **PASS** | 748 | Prestazioni Solana: 100 transazioni firmate con latenza < 2000 ms | 100 tx: media=6,79 ms, p99=12 ms, max=12 ms, throughput=137,2 tx/s (< 2000 ms) |
| RNF-02 | RNF | RNF-02, CU-09 3a | **PASS** | 45 | Efficienza Data Wiping (<= 30 min OK; > 30 min genera alert admin) | 28 min conforme; 42 min segnalato automaticamente ad AMMINISTRATORE |
| RNF-03 | RNF | RNF-03, RF-07 | **PASS** | 354 | Efficienza CV YOLOv8: tasso falsi positivi <= 10% su 30 immagini | TP=15 FP=0 TN=15 FN=0 | FPR=0,0% (<=10%), Precision=100,0%, Recall=100,0% |
| RNF-04 | RNF | RNF-04 | **PASS** | 8 | Rifiuto transazioni Solana prive di firma o firmate con chiave errata | 100% delle transazioni non firmate o forgiate respinte |
| RNF-05 | RNF | RNF-05 | **PASS** | 41 | Audit GDPR Art. 17: zero PII in chiaro su IPFS e Solana | Audit completato: 0 occorrenze di email, username o password su Solana e IPFS |
| RNF-06 | RNF | RNF-06 | **PASS** | 6 | Determinismo Smart Contract e ispezionabilità pubblica del ledger | Ledger e stato PDA pubblicamente ispezionabili e deterministici |
| RNF-07 | RNF | RNF-07 | **PASS** | 1 | Conformità ESPR (UE 2023/1669): range [1,5] e monotonicità | Indice R sempre in [1.00, 5.00] e strettamente non crescente rispetto al danno |
