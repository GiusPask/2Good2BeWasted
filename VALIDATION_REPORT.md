# Report di Validazione — 2Good2BeWasted (Gruppo 64)

- **Test eseguiti**: 31
- **Superati (PASS)**: 31
- **Falliti (FAIL)**: 0
- **Tasso di successo**: 100,0%

## Metriche RNF Misurate

- **RNF-01 (Latenza Solana, 100 tx Ed25519)**: media `5.75 ms`, p99 `10 ms`, max `11 ms`, throughput `161.03 tx/s` (soglia `< 2000 ms`)
- **RNF-03 (Computer Vision, 30 PNG reali)**: TP=`15`, FP=`0`, TN=`15`, FN=`0`, **FPR=`0.0%`** (soglia `<= 10%`), Precision=`100.0%`, Recall=`100.0%`

## Dettaglio Test

| ID | Categoria | Requisiti | Esito | Durata (ms) | Descrizione | Dettagli |
|---|---|---|---|---:|---|---|
| UT-01 | UNIT | RF-02, CU-04 | **PASS** | 29 | Parsing e validazione QR DPP (URL EPREL, JSON UE 2023/1669, testo PDF, pipe) | Formati URL EPREL, JSON UE 2023/1669, testo PDF IT e pipe validati; invalidi rifiutati |
| UT-02 | UNIT | RF-20, CU-06 | **PASS** | 1 | Validazione questionario utente (completo vs incompleto) | Rilevati correttamente campi mancanti (3) e difetti dichiarati (2) |
| UT-03 | UNIT | RF-22, CU-08 | **PASS** | 5 | Validazione spedizione e codice tracking corriere | Validazione vettori e regex tracking verificata |
| UT-04 | UNIT | RF-05, RNF-07 | **PASS** | 9 | Formula IndiceRiparabilita su caso pesato standard | danno=0.30, salute=0.70, R=3.45 -> CLASSE_B -> LOOP_A |
| UT-05 | UNIT | RF-06, RF-09 | **PASS** | 0 | Confini di classe riparabilità (A/B/C/D/E) e Loop A/B | Tutti i 10 valori di confine e il routing A/B verificati |
| UT-06 | UNIT | RF-05, RF-09 | **PASS** | 0 | Regola critica Scheda Madre (gravità >= 0.80 => R = 1.00) | Con SCHEDA_MADRE=0.80 e indiceUE=5.00 -> R=1.00, CLASSE_E, LOOP_B |
| UT-07 | UNIT | CU-14 | **PASS** | 7 | Rifiuto associazione errata componenti-immagini (CU-14 2a) | Rilevati correttamente sia ordine invertito che lista incompleta |
| UT-08 | UNIT | RF-15, RF-19, CU-20 | **PASS** | 2 | SHA-256 e confronto byte-by-byte sensibile a 1 singolo bit | Hash originali identici OK; 1-bit flip rilevato |
| UT-09 | UNIT | RNF-04 | **PASS** | 47 | Firme Ed25519 valide vs forgiate | Verifica crittografica Ed25519 conforme |
| UT-10 | UNIT | RNF-06 | **PASS** | 0 | Derivazione deterministica PDA Solana (Base58) | PDA deterministico: xo5iZpaaRU1zVW... |
| UT-11 | UNIT | RF-01, CU-03 | **PASS** | 2 | Matrice permessi RBAC per tutti i 5 ruoli | RBAC isolato correttamente per tutti e 5 i ruoli |
| UT-12 | UNIT | RF-01 | **PASS** | 85 | Hashing password PBKDF2-HMAC-SHA256 con salt univoco | PBKDF2 salato verificato con successo |
| UT-13 | UNIT | RF-02, RF-03, RNF-07 | **PASS** | 13 | Verifica completa 25 campi Samsung SM-F976B (EPREL 2600776) e formula UE | Tutti i 25 campi SM-F976B verificati | Indice UE dichiarato=2,78, calcolato=2,79 (Classe C) |
| UT-14 | UNIT | RF-02, RNF-07 | **PASS** | 1 | Rifiuto dispositivi non Android o con sotto-punteggi UE incoerenti | Dispositivi non Android e indici UE contraffatti/incoerenti respinti |
| UT-15 | UNIT | RF-03, RF-04 | **PASS** | 14 | Persistenza e ricarica JSONB dei 25 campi EPREL su RepositoryPostgreSQL | Round-trip JSONB PostgreSQL di tutti i 25 campi EPREL verificato |
| E2E-01 | E2E | RF-01..RF-22 | **PASS** | 409 | Ciclo completo Loop A (Ricondizionamento) CU-01 -> CU-20 | R=4.18, CLASSE_B, stato=COMPLETATO, integrità=100% |
| E2E-02 | E2E | RF-05..RF-19 | **PASS** | 193 | Ciclo completo Loop B (Scheda Madre critica -> Classe E -> Riciclo) | R=1.00 (regola critica), CLASSE_E, LOOP_B, stato=COMPLETATO |
| E2E-03 | E2E | RF-19, CU-20 | **PASS** | 47 | Tamper Detection: alterazione 1 bit certificato IPFS (CU-20 4a) | Manomissione 1-bit rilevata correttamente: badge=DOCUMENTO ALTERATO — Verifica Fallita! |
| E2E-04 | E2E | CU-03, CU-09, CU-10, CU-17 | **PASS** | 191 | Scenari alternativi: guasto HW, dati residui, HITL, cambio ruolo, esito negativo | Tutti i 5 scenari alternativi verificati con successo |
| E2E-05 | E2E | RF-01, RF-03, RF-08, RF-12 | **PASS** | 104 | Persistenza e ricarica su disco (Account, PostgreSQL, IPFS, Solana) | Account (4), ruoli, keypair Ed25519, PostgreSQL JSONB, IPFS e Solana ricaricati al 100% |
| E2E-06 | E2E | RF-01, RF-04, RF-13, CU-03 | **PASS** | 685 | Isolamento visibilità e azioni RBAC per tutti i 5 ruoli | Isolamento OK: Admin=5, Utente2=0 altrui, LoopA=2, LoopB=2, notifiche U1=2 / U2=1 |
| E2E-07 | E2E | RF-01, RF-16, CU-03 | **PASS** | 439 | Aggiornamento ruolo dinamico su qualsiasi account (incluso admin) | Promozioni dinamiche UTENTE -> LOOP_A -> LOOP_B -> ADMIN e declassamento ex-admin verificati |
| E2E-08 | E2E | RF-07, RF-08, CU-12, CU-14 | **PASS** | 589 | API Upload immagini reali (PNG/JPEG) in Fase 3 CV e MIME type | Upload 400 su incompleto, 200 su mix JPEG/PNG con MIME e byte identici, 200 su parziale con fillMissing |
| E2E-09 | E2E | RF-04, RF-13, CU-15 | **PASS** | 496 | Visualizzazione globale database IPFS/PG/Solana e RBAC GET /api/explorer/ipfs/{cid} | IPFS=32 oggetti (img+cert HTTP 200), PG/Solana OK per op/admin, 403 su utente/loopA/loopB |
| RNF-01 | RNF | RNF-01 | **PASS** | 625 | Prestazioni Solana: 100 transazioni firmate con latenza < 2000 ms | 100 tx: media=5,75 ms, p99=10 ms, max=11 ms, throughput=161,0 tx/s (< 2000 ms) |
| RNF-02 | RNF | RNF-02, CU-09 3a | **PASS** | 50 | Efficienza Data Wiping (<= 30 min OK; > 30 min genera alert admin) | 28 min conforme; 42 min segnalato automaticamente ad AMMINISTRATORE |
| RNF-03 | RNF | RNF-03, RF-07 | **PASS** | 303 | Efficienza CV YOLOv8: tasso falsi positivi <= 10% su 30 immagini | TP=15 FP=0 TN=15 FN=0 | FPR=0,0% (<=10%), Precision=100,0%, Recall=100,0% |
| RNF-04 | RNF | RNF-04 | **PASS** | 4 | Rifiuto transazioni Solana prive di firma o firmate con chiave errata | 100% delle transazioni non firmate o forgiate respinte |
| RNF-05 | RNF | RNF-05 | **PASS** | 32 | Audit GDPR Art. 17: zero PII in chiaro su IPFS e Solana | Audit completato: 0 occorrenze di email, username o password su Solana e IPFS |
| RNF-06 | RNF | RNF-06 | **PASS** | 4 | Determinismo Smart Contract e ispezionabilità pubblica del ledger | Ledger e stato PDA pubblicamente ispezionabili e deterministici |
| RNF-07 | RNF | RNF-07 | **PASS** | 0 | Conformità ESPR (UE 2023/1669): range [1,5] e monotonicità | Indice R sempre in [1.00, 5.00] e strettamente non crescente rispetto al danno |
