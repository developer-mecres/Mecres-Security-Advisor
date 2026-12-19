# Maps each step to the string keys in the supplied translations (strings_country_steps.xml).
STEP_KEYS = {
 ("IN","aadhaar"):("in_aadhaar","in_aadhaar_s"), ("IN","in_sims"):("in_sims","in_sims_s"), ("IN","in_chakshu"):("in_chakshu","in_chakshu_s"),
 ("US","eq"):("us_eq","us_eq_s"), ("US","ex"):("us_ex","us_free"), ("US","tu"):("us_tu","us_free"),
 ("GB","ukcr"):("uk_cr","uk_cr_s"), ("GB","cifas"):("uk_cifas","uk_cifas_s"), ("GB","uk_report"):("step_save_report","uk_report_s"),
 ("CA","cacr"):("ca_cr","ca_cr_s"), ("CA","ca_alert"):("ca_alert","ca_alert_s"), ("CA","ca_freeze"):("ca_freeze","ca_freeze_s"), ("CA","ca_report"):("step_save_report","ca_report_s"),
 ("AU","au_ban"):("au_ban","au_ban_s"), ("AU","au_idcare"):("step_save_idcare","au_idcare_s"),
 ("NZ","nz_report"):("nz_report","nz_report_s"), ("NZ","nz_freeze"):("nz_freeze","nz_freeze_s"), ("NZ","nz_idcare"):("step_save_idcare","nz_idcare_s"),
 ("IE","ie_ccr"):("nz_report","ie_ccr_s"), ("IE","ie_notice"):("ie_notice","ie_notice_s"),
}
# Every other step uses "<country>_<suffix>" keys: e.g. de_schufa / de_schufa_s.
def step_keys(iso, sid):
    if (iso, sid) in STEP_KEYS: return STEP_KEYS[(iso, sid)]
    return (sid, sid + "_s")

HELP = {
 "IN": dict(steps=["help_in_1","help_change_pw","help_in_3","help_keep_proof"], name="help_in_hl", web="help_in_web"),
 "US": dict(steps=["help_call_bank_card","help_change_pw","help_us_3","help_us_4"], name="help_us_hl", web="help_us_web"),
 "GB": dict(steps=["help_call_bank_card","help_change_pw","help_uk_3","help_keep_proof"], name="help_uk_hl", web="help_uk_web"),
}
GENERIC_HELP = ["help_call_bank_card", "help_change_pw", "help_keep_proof"]
COMMON = {"g2":"id_2fa_google", "wa":"id_2fa_whatsapp", "bk":"id_2fa_bank", "pm":"id_use_pm", "fmd":"id_fmd"}
