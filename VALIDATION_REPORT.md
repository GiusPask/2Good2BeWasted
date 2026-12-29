# Report di Validazione — 2Good2BeWasted (Gruppo 64)

- **Test eseguiti**: 33
- **Superati (PASS)**: 33
- **Falliti (FAIL)**: 0
- **Tasso di successo**: 100,0%

## Metriche RNF Misurate

- **RNF-01 (Latenza Solana, 100 tx Ed25519)**: media `9.72 ms`, p99 `16 ms`, max `18 ms`, throughput `97.66 tx/s` (soglia `< 2000 ms`)
- **RNF-03 (Computer Vision, 30 PNG reali)**: TP=`15`, FP=`0`, TN=`15`, FN=`0`, **FPR=`0.0%`** (soglia `<= 10%`), Precision=`100.0%`, Recall=`100.0%`

## Dettaglio Test

| ID | Categoria | Requisiti | Esito | Durata (ms) | Descrizione | Dettagli |
|---|---|---|---|---:|---|---|
| UT-01 | UNIT | RF-02, CU-04 | **PASS** | 79 | Parsing e validazione QR DPP (URL EPREL, JSON UE 2023/1669, testo PDF, pipe) | Formati URL EPREL, JSON UE 2023/1669, testo PDF IT e pipe validati; invalidi rifiutati |
| UT-02 | UNIT | RF-20, CU-06 | **PASS** | 4 | Validazione questionario utente (completo vs incompleto) | Rilevati correttamente campi mancanti (3) e difetti dichiarati (2) |
| UT-03 | UNIT | RF-22, CU-08 | **PASS** | 11 | Validazione spedizione e codice tracking corriere | Validazione vettori e regex tracking verificata |
| UT-04 | UNIT | RF-05, RNF-07 | **PASS** | 20 | Formula IndiceRiparabilita su caso pesato standard | Formula 80/20 OK: standard=3.94 (B/A), UE=2.20 sano=4.12 (B/A), UE=4.60 distrutto=1.72 (E/B) |
| UT-05 | UNIT | RF-06, RF-09 | **PASS** | 0 | Confini di classe riparabilità (A/B/C/D/E) e Loop A/B | Tutti i 10 valori di confine e il routing A/B verificati |
| UT-06 | UNIT | RF-05, RF-09 | **PASS** | 0 | Regola critica Scheda Madre (gravità >= 0.80 => R = 1.00) | Con SCHEDA_MADRE=0.80 e indiceUE=5.00 -> R=1.00, CLASSE_E, LOOP_B |
| UT-07 | UNIT | CU-14 | **PASS** | 17 | Rifiuto associazione errata componenti-immagini (CU-14 2a) | Rilevati correttamente sia ordine invertito che lista incompleta |
| UT-08 | UNIT | RF-15, RF-19, CU-20 | **PASS** | 4 | SHA-256 e confronto byte-by-byte sensibile a 1 singolo bit | Hash originali identici OK; 1-bit flip rilevato |
| UT-09 | UNIT | RNF-04 | **PASS** | 138 | Firme Ed25519 valide vs forgiate | Verifica crittografica Ed25519 conforme |
| UT-10 | UNIT | RNF-06 | **PASS** | 1 | Derivazione deterministica PDA Solana (Base58) | PDA deterministico: D7ZeHJN5BFfqTT... |
| UT-11 | UNIT | RF-01, CU-03 | **PASS** | 5 | Matrice permessi RBAC per tutti i 5 ruoli | RBAC isolato correttamente per tutti e 5 i ruoli |
| UT-12 | UNIT | RF-01 | **PASS** | 182 | Hashing password PBKDF2-HMAC-SHA256 con salt univoco | PBKDF2 salato verificato con successo |
| UT-13 | UNIT | RF-02, RF-03, RNF-07 | **PASS** | 40 | Verifica completa estrazione 25 campi Samsung SM-F976B (EPREL 2600776) | Tutti i 25 campi SM-F976B estratti fedelmente | Indice UE=2,78, Classe UE=C (nessun ricalcolo) |
| UT-14 | UNIT | RF-02, RNF-07 | **PASS** | 7 | Rifiuto dispositivi non Android/Smartphone e sola estrazione (nessun calcolo) di indice/classe UE | Non Android/Smartphone rifiutati; indice UE e classe UE estratti senza alcun calcolo |
| UT-15 | UNIT | RF-03, RF-04 | **PASS** | 47 | Persistenza e ricarica JSONB dei 25 campi EPREL su RepositoryPostgreSQL | Round-trip JSONB PostgreSQL di tutti i 25 campi EPREL verificato |
| E2E-01 | E2E | RF-01..RF-22 | **PASS** | 1174 | Ciclo completo Loop A (Ricondizionamento) CU-01 -> CU-20 | R=4.55, CLASSE_A, stato=COMPLETATO, integrità=100% |
| E2E-02 | E2E | RF-05..RF-19 | **PASS** | 400 | Ciclo completo Loop B (Scheda Madre critica -> Classe E -> Riciclo) | R=1.00 (regola critica), CLASSE_E, LOOP_B, stato=COMPLETATO |
| E2E-03 | E2E | RF-19, CU-20 | **PASS** | 98 | Tamper Detection: alterazione 1 bit certificato IPFS (CU-20 4a) | Manomissione 1-bit rilevata correttamente: badge=DOCUMENTO ALTERATO — Verifica Fallita! |
| E2E-04 | E2E | CU-03, CU-09, CU-10, CU-17 | **PASS** | 439 | Scenari alternativi: guasto HW, dati residui, HITL, cambio ruolo, esito negativo | Tutti i 5 scenari alternativi verificati con successo |
| E2E-05 | E2E | RF-01, RF-03, RF-08, RF-12 | **PASS** | 281 | Persistenza e ricarica su disco (Account, PostgreSQL, IPFS, Solana) | Account (4), ruoli, keypair Ed25519, PostgreSQL JSONB, IPFS e Solana ricaricati al 100% |
| E2E-06 | E2E | RF-01, RF-04, RF-13, CU-03 | **PASS** | 1018 | Isolamento visibilità e azioni RBAC per tutti i 5 ruoli | Isolamento OK: Admin=5, Utente2=0 altrui, LoopA=2, LoopB=2, notifiche U1=2 / U2=1 |
| E2E-07 | E2E | RF-01, RF-16, CU-03 | **PASS** | 745 | Aggiornamento ruolo dinamico su qualsiasi account (incluso admin) | Promozioni dinamiche UTENTE -> LOOP_A -> LOOP_B -> ADMIN e declassamento ex-admin verificati |
| E2E-08 | E2E | RF-07, RF-08, CU-12, CU-14 | **PASS** | 1391 | API Upload immagini reali (PNG/JPEG) in Fase 3 CV e MIME type | Upload 400 su incompleto, 200 su mix JPEG/PNG con MIME e byte identici, 200 su parziale con fillMissing |
| E2E-09 | E2E | RF-04, RF-13, CU-15 | **PASS** | 999 | Visualizzazione globale database IPFS/PG/Solana e RBAC GET /api/explorer/ipfs/{cid} | IPFS=32 oggetti (img+cert HTTP 200), PG/Solana OK per op/admin, 403 su utente/loopA/loopB |
| E2E-10 | E2E | CU-09 2a, CU-14, CU-18, CU-20, RNF-05 | **PASS** | 201 | Controllo rigido CV solo SANITIZZATO e instradamento diretto Loop B per guasto HW (NIST Destroy) | CV bloccata su IN_VERIFICA; guasto HW -> Loop B (R=1.00, CLASSE_E) -> NIST Destroy 100% integro e GDPR OK |
| E2E-11 | E2E | RF-03, RF-08, RF-12, CU-09 2a | **PASS** | 285 | Persistenza e ricarica su disco di dispositivi (tutti gli stati), immagini CV e notifiche | 3 dispositivi (COMPLETATO/IN_VERIFICA+guastoHW/REGISTRATO), 6 img CV e 3 notifiche ricaricati su 2 riavvii |
| RNF-01 | RNF | RNF-01 | **PASS** | 1031 | Prestazioni Solana: 100 transazioni firmate con latenza < 2000 ms | 100 tx: media=9,72 ms, p99=16 ms, max=18 ms, throughput=97,7 tx/s (< 2000 ms) |
| RNF-02 | RNF | RNF-02, CU-09 3a | **PASS** | 83 | Efficienza Data Wiping (<= 30 min OK; > 30 min genera alert admin) | 28 min conforme; 42 min segnalato automaticamente ad AMMINISTRATORE |
| RNF-03 | RNF | RNF-03, RF-07 | **PASS** | 401 | Efficienza CV YOLOv8: tasso falsi positivi <= 10% su 30 immagini | TP=15 FP=0 TN=15 FN=0 | FPR=0,0% (<=10%), Precision=100,0%, Recall=100,0% |
| RNF-04 | RNF | RNF-04 | **PASS** | 9 | Rifiuto transazioni Solana prive di firma o firmate con chiave errata | 100% delle transazioni non firmate o forgiate respinte |
| RNF-05 | RNF | RNF-05 | **PASS** | 54 | Audit GDPR Art. 17: zero PII in chiaro su IPFS e Solana | Audit completato: 0 occorrenze di email, username o password su Solana e IPFS |
| RNF-06 | RNF | RNF-06 | **PASS** | 12 | Determinismo Smart Contract e ispezionabilità pubblica del ledger | Ledger e stato PDA pubblicamente ispezionabili e deterministici |
| RNF-07 | RNF | RNF-07 | **PASS** | 2 | Conformità ESPR (UE 2023/1669): range [1,5] e monotonicità | Indice R sempre in [1.00, 5.00] e strettamente non crescente rispetto al danno |
