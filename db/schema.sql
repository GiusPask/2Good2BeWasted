-- Schema PostgreSQL con supporto JSONB per 2Good2BeWasted (Gruppo 64)
-- Conformità: RF-01, RF-03, RF-04, RF-05, RF-10, RF-11, RNF-05 (GDPR Art. 17)

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE IF NOT EXISTS attori (
    id_attore UUID PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE,
    email VARCHAR(160) NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    ruolo VARCHAR(32) NOT NULL CHECK (ruolo IN (
        'UTENTE',
        'OPERATORE',
        'AMMINISTRATORE',
        'RICONDIZIONATORE_LOOP_A',
        'RICICLATORE_LOOP_B'
    )),
    wallet_pubkey VARCHAR(64) NOT NULL UNIQUE,
    stato_account VARCHAR(24) NOT NULL DEFAULT 'ATTIVO',
    timestamp_creazione TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS dpp_passports (
    uuid UUID PRIMARY KEY,
    numero_eprel VARCHAR(32),
    qr_url_eprel TEXT,
    data_immissione_mercato_ue VARCHAR(20),
    titolo VARCHAR(200) NOT NULL,
    marchio VARCHAR(80) NOT NULL,
    identificativo_modello VARCHAR(120) NOT NULL,
    anno_produzione INTEGER,
    tipo_dispositivo VARCHAR(40) NOT NULL DEFAULT 'Smartphone',
    sistema_operativo VARCHAR(40) NOT NULL DEFAULT 'Android',
    classe_efficienza_energetica CHAR(1),
    batteria_sostituibile_utente BOOLEAN,
    durata_batteria_ore INTEGER,
    durata_batteria_cicli INTEGER,
    capacita_nominale_batteria_mah INTEGER,
    custodia_protettiva BOOLEAN,
    cadute_libere_senza_difetti INTEGER,
    cadute_libere_stato_esteso INTEGER,
    classe_affidabilita_caduta CHAR(1),
    grado_protezione_ip VARCHAR(10),
    profondita_immersione_m NUMERIC(4,2),
    resistenza_graffi_mohs INTEGER,
    caricabatterie_potenza_w INTEGER,
    caricabatterie_tipo_presa VARCHAR(32),
    anni_aggiornamenti_os INTEGER,
    classe_riparabilita_ue CHAR(1),
    indice_ue NUMERIC(4,2) NOT NULL CHECK (indice_ue >= 1.00 AND indice_ue <= 5.00),
    s_dd NUMERIC(4,2),
    s_f NUMERIC(4,2),
    s_t NUMERIC(4,2),
    s_sp NUMERIC(4,2),
    s_su NUMERIC(4,2),
    s_ri NUMERIC(4,2),
    durata_minima_garanzia_mesi INTEGER,
    stato_pubblicazione VARCHAR(40) NOT NULL DEFAULT 'PUBBLICATO',
    payload_jsonb JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_dpp_eprel ON dpp_passports (numero_eprel);
CREATE INDEX IF NOT EXISTS idx_dpp_payload_gin ON dpp_passports USING GIN (payload_jsonb);

CREATE TABLE IF NOT EXISTS dispositivi (
    codice_univoco UUID PRIMARY KEY,
    owner_id UUID NOT NULL REFERENCES attori(id_attore),
    dpp_uuid UUID NOT NULL REFERENCES dpp_passports(uuid),
    modello VARCHAR(120) NOT NULL,
    qr_code TEXT NOT NULL,
    stato VARCHAR(32) NOT NULL CHECK (stato IN (
        'REGISTRATO',
        'SPEDITO',
        'IN_VERIFICA',
        'SANITIZZATO',
        'ANALIZZATO',
        'INSTRADATO_LOOP_A',
        'INSTRADATO_LOOP_B',
        'COMPLETATO'
    )),
    pda_solana VARCHAR(64),
    note_esito TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS questionari (
    id_questionario UUID PRIMARY KEY,
    codice_univoco UUID NOT NULL UNIQUE REFERENCES dispositivi(codice_univoco) ON DELETE CASCADE,
    risposte_jsonb JSONB NOT NULL,
    difetti_dichiarati JSONB NOT NULL DEFAULT '[]'::jsonb,
    data_compilazione TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS spedizioni (
    id_spedizione UUID PRIMARY KEY,
    codice_univoco UUID NOT NULL UNIQUE REFERENCES dispositivi(codice_univoco) ON DELETE CASCADE,
    corriere VARCHAR(40) NOT NULL,
    numero_tracking VARCHAR(64) NOT NULL,
    indirizzo_azienda TEXT NOT NULL,
    stato_consegna VARCHAR(40) NOT NULL,
    data_invio TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS certificati_sanitizzazione (
    id_certificato UUID PRIMARY KEY,
    codice_univoco UUID NOT NULL UNIQUE REFERENCES dispositivi(codice_univoco) ON DELETE CASCADE,
    standard_nist VARCHAR(40) NOT NULL DEFAULT 'NIST SP 800-88',
    metodo VARCHAR(120) NOT NULL,
    durata_minuti INTEGER NOT NULL,
    esito_positivo BOOLEAN NOT NULL,
    cid_ipfs VARCHAR(80),
    hash_sha256 CHAR(64),
    pda_solana VARCHAR(64),
    tx_signature VARCHAR(128),
    data_esecuzione TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS analisi_cv (
    id_analisi UUID PRIMARY KEY,
    codice_univoco UUID NOT NULL UNIQUE REFERENCES dispositivi(codice_univoco) ON DELETE CASCADE,
    cid_ipfs_immagini VARCHAR(80) NOT NULL,
    hash_sha256_immagini CHAR(64) NOT NULL,
    tasso_falsi_positivi NUMERIC(4,3) NOT NULL CHECK (tasso_falsi_positivi <= 0.100),
    dettaglio_rilevazioni_jsonb JSONB NOT NULL,
    data_analisi TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS indici_riparabilita (
    id_indice UUID PRIMARY KEY,
    codice_univoco UUID NOT NULL UNIQUE REFERENCES dispositivi(codice_univoco) ON DELETE CASCADE,
    indice_ue NUMERIC(4,2) NOT NULL,
    danno_totale NUMERIC(5,4) NOT NULL,
    salute_residua NUMERIC(5,4) NOT NULL,
    valore_r NUMERIC(4,2) NOT NULL CHECK (valore_r >= 1.00 AND valore_r <= 5.00),
    classe_assegnata VARCHAR(16) NOT NULL CHECK (classe_assegnata IN ('CLASSE_A','CLASSE_B','CLASSE_C','CLASSE_D','CLASSE_E')),
    percorso VARCHAR(40) NOT NULL CHECK (percorso IN ('LOOP_A_RICONDIZIONAMENTO','LOOP_B_RICICLO_MATERIE_PRIME')),
    tx_signature VARCHAR(128),
    calcolato_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
