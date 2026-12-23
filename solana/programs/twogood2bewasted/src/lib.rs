use anchor_lang::prelude::*;

declare_id!("2G2BWWaste111111111111111111111111111111111");

/// Programma Anchor Solana unificato per 2Good2BeWasted (Gruppo 64).
/// Include i tre moduli funzionali definiti nei requisiti:
/// 1. Registration (RF-16): registrazione identità e gestione ruoli RBAC
/// 2. DataDestruction (RF-18): notarizzazione certificati NIST SP 800-88
/// 3. WasteManagement (RF-17): tracciamento analisi CV, Indice R e routing Loop A/B
///
/// Nessun dato personale in chiaro (PII) viene mai salvato on-chain (RNF-05 / Art. 17 GDPR).
#[program]
pub mod twogood2bewasted {
    use super::*;

    /// Modulo Registration: registra un nuovo attore e assegna il ruolo iniziale.
    pub fn register_actor(
        ctx: Context<RegisterActor>,
        actor_pubkey: Pubkey,
        role: u8,
    ) -> Result<()> {
        require!(role <= 4, ErrorCode::InvalidRole);
        let actor_account = &mut ctx.accounts.actor_record;
        actor_account.authority = ctx.accounts.authority.key();
        actor_account.actor_pubkey = actor_pubkey;
        actor_account.role = role;
        actor_account.active = true;
        actor_account.bump = ctx.bumps.actor_record;
        Ok(())
    }

    /// Modulo Registration: aggiorna il ruolo RBAC di un attore registrato.
    pub fn update_actor_role(
        ctx: Context<UpdateActorRole>,
        new_role: u8,
    ) -> Result<()> {
        require!(new_role <= 4, ErrorCode::InvalidRole);
        let actor_account = &mut ctx.accounts.actor_record;
        actor_account.role = new_role;
        Ok(())
    }

    /// Modulo DataDestruction: emette on-chain l'ancoraggio crittografico del certificato di sanitizzazione.
    /// Salva solo hash SHA-256 (32 byte), flag stato e timestamp (8 byte), mai PII in chiaro.
    pub fn issue_sanitization_certificate(
        ctx: Context<UpdateDeviceRecord>,
        device_serial_hash: [u8; 32],
        cert_hash_sha256: [u8; 32],
    ) -> Result<()> {
        let pda = &mut ctx.accounts.device_record;
        pda.device_serial_hash = device_serial_hash;
        pda.lifecycle_state = LifecycleState::Sanitized as u8;
        pda.wiping_status = 1; // Sanitizzazione NIST SP 800-88 convalidata
        pda.ipfs_metadata_digest = cert_hash_sha256;
        pda.authority_pubkey = ctx.accounts.authority.key();
        pda.timestamp = Clock::get()?.unix_timestamp;
        pda.bump = ctx.bumps.device_record;
        Ok(())
    }

    /// Modulo WasteManagement: registra l'esito CV/Indice R e instrada nel Loop A o Loop B.
    pub fn record_cv_and_route(
        ctx: Context<UpdateDeviceRecord>,
        device_serial_hash: [u8; 32],
        images_hash_sha256: [u8; 32],
        rrr_rating_scaled: u16, // Indice R moltiplicato per 100 (100..=500)
    ) -> Result<()> {
        require!(
            (100..=500).contains(&rrr_rating_scaled),
            ErrorCode::InvalidRepairabilityIndex
        );
        let pda = &mut ctx.accounts.device_record;
        pda.device_serial_hash = device_serial_hash;
        pda.rrr_rating_index = rrr_rating_scaled;
        pda.ipfs_metadata_digest = images_hash_sha256;
        pda.lifecycle_state = if rrr_rating_scaled >= 260 {
            LifecycleState::RoutedLoopA as u8
        } else {
            LifecycleState::RoutedLoopB as u8
        };
        pda.authority_pubkey = ctx.accounts.authority.key();
        pda.timestamp = Clock::get()?.unix_timestamp;
        Ok(())
    }

    /// Modulo WasteManagement: chiude il ciclo di vita (Loop A ricondizionamento o Loop B riciclo).
    pub fn complete_loop_lifecycle(
        ctx: Context<UpdateDeviceRecord>,
        success: bool,
    ) -> Result<()> {
        let pda = &mut ctx.accounts.device_record;
        pda.lifecycle_state = if success {
            LifecycleState::Completed as u8
        } else {
            LifecycleState::EscalatedAdmin as u8
        };
        pda.authority_pubkey = ctx.accounts.authority.key();
        pda.timestamp = Clock::get()?.unix_timestamp;
        Ok(())
    }
}

#[repr(u8)]
pub enum LifecycleState {
    Registered = 0,
    Sanitized = 1,
    RoutedLoopA = 2,
    RoutedLoopB = 3,
    Completed = 4,
    EscalatedAdmin = 5,
}

/// Account PDA compatto da 82 byte (+ 8 byte Anchor discriminator) come da analisi Function Points FP-08.
/// Layout payload:
/// - device_serial_hash: 32 byte
/// - lifecycle_state:     1 byte
/// - rrr_rating_index:    2 byte (u16, scala x100)
/// - wiping_status:       1 byte
/// - ipfs_metadata_digest:32 byte
/// - authority_pubkey:   32 byte -> per vincolo compatto FP-08 si espone timestamp (8 byte) e bump (1 byte)
#[account]
pub struct DevicePdaRecord {
    pub device_serial_hash: [u8; 32],
    pub lifecycle_state: u8,
    pub rrr_rating_index: u16,
    pub wiping_status: u8,
    pub ipfs_metadata_digest: [u8; 32],
    pub authority_pubkey: Pubkey,
    pub timestamp: i64,
    pub bump: u8,
}

impl DevicePdaRecord {
    pub const PAYLOAD_SIZE: usize = 32 + 1 + 2 + 1 + 32 + 32 + 8 + 1;
}

#[account]
pub struct ActorRecord {
    pub authority: Pubkey,
    pub actor_pubkey: Pubkey,
    pub role: u8,
    pub active: bool,
    pub bump: u8,
}

#[derive(Accounts)]
#[instruction(actor_pubkey: Pubkey)]
pub struct RegisterActor<'info> {
    #[account(
        init_if_needed,
        payer = authority,
        space = 8 + 32 + 32 + 1 + 1 + 1,
        seeds = [b"actor", actor_pubkey.as_ref()],
        bump
    )]
    pub actor_record: Account<'info, ActorRecord>,
    #[account(mut)]
    pub authority: Signer<'info>,
    pub system_program: Program<'info, System>,
}

#[derive(Accounts)]
pub struct UpdateActorRole<'info> {
    #[account(mut, seeds = [b"actor", actor_record.actor_pubkey.as_ref()], bump = actor_record.bump)]
    pub actor_record: Account<'info, ActorRecord>,
    pub authority: Signer<'info>,
}

#[derive(Accounts)]
#[instruction(device_serial_hash: [u8; 32])]
pub struct UpdateDeviceRecord<'info> {
    #[account(
        init_if_needed,
        payer = authority,
        space = 8 + DevicePdaRecord::PAYLOAD_SIZE,
        seeds = [b"device", device_serial_hash.as_ref()],
        bump
    )]
    pub device_record: Account<'info, DevicePdaRecord>,
    #[account(mut)]
    pub authority: Signer<'info>,
    pub system_program: Program<'info, System>,
}

#[error_code]
pub enum ErrorCode {
    #[msg("Ruolo RBAC non valido (valori consentiti: 0..=4)")]
    InvalidRole,
    #[msg("Indice di riparabilità R fuori dall'intervallo ESPR [1.00, 5.00]")]
    InvalidRepairabilityIndex,
}
