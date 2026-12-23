# 2Good2BeWasted — Gruppo 64

**Autori:** Giuseppe Pascoschi, Marco Procacci  
**Corso:** Ingegneria del Software

Sistema software per il tracciamento del fine vita dei dispositivi Android (RAEE) conforme al Regolamento **(UE) 2023/1669 (ESPR)**, norma **EN 45554:2020**, **GDPR Art. 17 (Diritto all'oblio)** e standard **NIST SP 800-88**, basato su architettura ibrida **off-chain (PostgreSQL JSONB + IPFS)** e **on-chain (Solana + Anchor PDA)**.

## Struttura del Repository

```text
2Good2BeWasted/
├── src/main/java/it/poliba/twogood2bewasted/
│   ├── model/         # Classi e 5 enum 1:1 con 64_Diagrammi-UML
│   ├── crypto/        # SHA-256 byte-by-byte, Base58, Ed25519, derivazione PDA, PBKDF2
│   ├── storage/       # RepositoryPostgreSQL (JSONB), RepositoryIPFS (CIDv0), JsonUtil
│   ├── blockchain/    # SolanaLedgerNode + 3 Smart Contract (Registration, DataDestruction, WasteManagement)
│   ├── service/       # WorkflowOrchestrator (CU-01..CU-20), DemoImageFactory
│   ├── api/           # WebServer HTTP REST (JDK 17)
│   └── Main.java      # Entry point applicazione
├── src/test/java/it/poliba/twogood2bewasted/
│   └── ValidationTestSuite.java   # Suite completa UT-01..12, E2E-01..05, RNF-01..07
├── solana/            # Smart contract reali Anchor/Rust (layout PDA 82 byte)
├── cv_module/         # Pipeline Python YOLOv8 + HITL opzionale
├── db/schema.sql      # Schema PostgreSQL 16 con JSONB e indici GIN
├── web/               # Frontend SPA in italiano (Dashboard, Fasi 1-4, Explorer, Admin)
├── docker-compose.yml # PostgreSQL 16 + IPFS Kubo opzionali
├── build.ps1          # Compilazione zero-dipendenze (JDK 17)
├── test.ps1           # Esecuzione suite di validazione + generazione report
└── run.ps1            # Avvio Web App su http://localhost:8080
```

## Requisiti

- **Java JDK 17+** (nessuna dipendenza Maven/Gradle richiesta per il core backend, la Web App e i test)
- *Opzionali:* Docker (per PostgreSQL 16 e IPFS Kubo), Rust/Anchor CLI (per compilare `solana/`), Python 3 + Ultralytics (per `cv_module/`)

## Comandi Rapidi (Windows PowerShell)

```powershell
# Compilare il progetto
.\build.ps1

# Eseguire la suite di validazione (genera VALIDATION_REPORT.md e validation-report.json)
.\test.ps1

# Avviare l'applicazione Web su http://localhost:8080
.\run.ps1
```

## Account Demo Preconfigurati

Tutti gli account hanno password `password123` e un keypair **Ed25519** registrato sul ledger Solana locale:
- `utente` (`UTENTE`)
- `operatore` (`OPERATORE`)
- `admin` (`AMMINISTRATORE`)
- `ricondizionatore` (`RICONDIZIONATORE_LOOP_A`)
- `riciclatore` (`RICICLATORE_LOOP_B`)

## Workflow Git e Strategia di Branching

Il repository adotta una struttura **Gitflow semplificata** per il lavoro del team (Gruppo 64):

```text
main (stabile / release)
 └── dev (integrazione e sviluppo)
      ├── feature/pascoschi   (Giuseppe Pascoschi — Modello, DPP UE 2023/1669, Crypto, Solana/Anchor, Service)
      └── feature/procacci    (Marco Procacci — Storage PostgreSQL/IPFS, API REST, CV YOLOv8, Web App, Test)
```

- **Nessun push diretto su `main`**: tutte le modifiche nascono sui branch `feature/pascoschi` o `feature/procacci` e vengono integrate in `dev`. Solo a fine milestone `dev` viene unito in `main`.
- **Flusso quotidiano**:
  ```powershell
  git checkout feature/pascoschi   # oppure feature/procacci
  git pull origin dev
  git add .
  git commit -m "Descrizione modifica"
  git push origin feature/pascoschi

  # Integrazione nel branch dev
  git checkout dev
  git pull origin dev
  git merge --no-ff feature/pascoschi
  git push origin dev
  ```
- **Attivare l'hook di protezione locale su `main`** (dopo un nuovo clone):
  ```powershell
  git config core.hooksPath .githooks
  ```
- **Protezione lato GitHub (consigliata)**: in *Settings → Branches → Add branch protection rule* per `main`, abilitare *Require a pull request before merging* e *Do not allow bypassing the above settings*.
