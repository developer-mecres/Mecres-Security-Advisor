# Source of the bundled identity content (section 9). Edit here, then run generate.py.
# Steps and sources come from the Security Advisor research of 2026-12-19 (thread task notes,
# "Identity steps by country"). confirm=True means the page was seen but details not read:
# those steps have no verified_on date and block release until re-checked (CHECK AT BUILD).
VERIFIED = "2026-12-19"

C = []  # (iso, english name)
def country(iso, name, steps=(), helplines=(), note=False, help_steps=None):
    C.append(dict(iso=iso, name=name, steps=list(steps), helplines=list(helplines), note=note, help_steps=help_steps))

def step(id, title, body, src, confirm=False):
    return dict(id=id, title=title, body=body, src=src, confirm=confirm)

def line(id, name, number, url, src, confirm=False):
    return dict(id=id, name=name, number=number, url=url, src=src, confirm=confirm)

country("IN", "India", [
    step("aadhaar", "Lock your Aadhaar biometrics", "Through UIDAI, on its website or the mAadhaar app. Needs your registered mobile number.", "https://uidai.gov.in"),
    step("in_sims", "Check mobile numbers in your name", "On Sanchar Saathi. Report any number you don't recognise.", "https://sancharsaathi.gov.in"),
    step("in_chakshu", "Report fraud calls and texts", "Use Chakshu on Sanchar Saathi.", "https://sancharsaathi.gov.in"),
], [line("in_1930", "National cyber crime helpline", "1930", "https://cybercrime.gov.in", "https://cybercrime.gov.in")],
   help_steps=["Call your bank and ask them to block your card or UPI.", "Change the password of any account you think was used.", "Report it to the cyber crime helpline below.", "Keep screenshots of messages and payments."])
country("US", "United States", [
    step("eq", "Freeze your credit at Equifax", "Free to place and lift. Stops new accounts in your name.", "https://consumer.ftc.gov/articles/credit-freezes-and-fraud-alerts"),
    step("ex", "Freeze your credit at Experian", "Free to place and lift.", "https://consumer.ftc.gov/articles/credit-freezes-and-fraud-alerts"),
    step("tu", "Freeze your credit at TransUnion", "Free to place and lift.", "https://consumer.ftc.gov/articles/credit-freezes-and-fraud-alerts"),
], [line("us_ftc", "Report fraud online: ReportFraud.ftc.gov and IdentityTheft.gov", None, "https://reportfraud.ftc.gov", "https://consumer.ftc.gov/articles/credit-freezes-and-fraud-alerts")],
   help_steps=["Call your bank using the number on your card.", "Change the password of any account you think was used.", "Report the scam to the FTC.", "If someone used your identity, make a recovery plan."])
country("GB", "United Kingdom", [
    step("ukcr", "Check your credit reports", "Free from Equifax, Experian and TransUnion. Look for credit you didn't apply for.", "https://ico.org.uk"),
    step("cifas", "Think about Cifas Protective Registration", "£30 for 2 years. Lenders run extra ID checks on applications in your name.", "https://www.cifas.org.uk/pr"),
    step("uk_report", "Save where to report fraud", "Report Fraud: 0300 123 2040 (England, Wales, Northern Ireland). In Scotland, Police Scotland on 101.", "https://www.reportfraud.police.uk"),
], [line("uk_rf", "Report Fraud (England, Wales, Northern Ireland)", "0300 123 2040", "https://www.reportfraud.police.uk", "https://www.reportfraud.police.uk"),
    line("uk_scot", "Police Scotland", "101", None, "https://www.reportfraud.police.uk")],
   help_steps=["Call your bank using the number on your card.", "Change the password of any account you think was used.", "Report it to Report Fraud, or Police Scotland in Scotland.", "Keep screenshots of messages and payments."])
country("CA", "Canada", [
    step("cacr", "Check your credit reports at Equifax and TransUnion", "Free. Look for accounts you don't know.", "https://www.canada.ca"),
    step("ca_alert", "Ask Equifax and TransUnion for a fraud alert", "Lenders must confirm it's you first. The bureaus may charge a fee.", "https://www.canada.ca"),
    step("ca_freeze", "Ask about a security freeze", "Available in some provinces and territories. Ask Equifax and TransUnion.", "https://www.canada.ca"),
    step("ca_report", "Save where to report fraud", "Canadian Anti-Fraud Centre: 1-888-495-8501.", "https://antifraudcentre-centreantifraude.ca"),
], [line("ca_cafc", "Canadian Anti-Fraud Centre", "1-888-495-8501", "https://reportcyberandfraud.canada.ca", "https://antifraudcentre-centreantifraude.ca")])
country("AU", "Australia", [
    step("au_ban", "Ask for a credit ban if you're at risk", "Free. Lasts 21 days and can be extended. Ask Equifax, Experian and TaleFin.", "https://www.oaic.gov.au"),
    step("au_idcare", "Save IDCARE's number", "Identity and cyber support: 1800 595 160.", "https://www.idcare.org"),
], [line("au_idcare_l", "IDCARE", "1800 595 160", "https://www.idcare.org", "https://www.idcare.org")])
country("NZ", "New Zealand", [
    step("nz_report", "Get your free credit report", "From Centrix, Equifax or illion.", "https://www.govt.nz"),
    step("nz_freeze", "Freeze your credit record if your details were stolen", "Ask one agency to pass it to the other two.", "https://www.govt.nz"),
    step("nz_idcare", "Save IDCARE's number", "Identity support in New Zealand: 0800 121 068.", "https://www.idcare.org"),
], [line("nz_idcare_l", "IDCARE", "0800 121 068", "https://www.idcare.org", "https://www.idcare.org")])
country("IE", "Ireland", [
    step("ie_ccr", "Get your free credit report", "From the Central Credit Register.", "https://www.centralcreditregister.ie"),
    step("ie_notice", "Ask for a suspected impersonation notice", "Added to your Central Credit Register report.", "https://www.centralcreditregister.ie"),
])
country("DE", "Germany", [step("de_schufa", "Get your free SCHUFA data copy", "Check it for credit you didn't apply for.", "https://www.schufa.de", confirm=True)])
country("FR", "France", [
    step("fr_bdf", "Check with Banque de France if you suspect ID theft", "It can tell you if credit or an account was opened in your name.", "https://www.cybermalveillance.gouv.fr"),
    step("fr_info", "Save Info Escroqueries: 0 805 805 817", "Free advice line from the Ministry of the Interior.", "https://www.cybermalveillance.gouv.fr"),
], [line("fr_info_l", "Info Escroqueries", "0 805 805 817", None, "https://www.cybermalveillance.gouv.fr")])
country("ES", "Spain", [step("es_017", "Save INCIBE's cyber helpline: 017", "Also on WhatsApp: 900 116 117.", "https://www.incibe.es", confirm=True)],
        [line("es_017_l", "INCIBE 017", "017", "https://www.incibe.es", "https://www.incibe.es", confirm=True)])
country("IT", "Italy", [step("it_pp", "Save where to report online fraud", "Polizia Postale, at commissariatodips.it.", "https://www.commissariatodips.it", confirm=True)])
country("PT", "Portugal", [step("pt_bdp", "Report lost or stolen ID to Banco de Portugal", "Free. Banks are warned within 5 working days. Needs a police report.", "https://www.bportugal.pt")])
country("NL", "Netherlands", [step("nl_cmi", "Know where to report identity fraud", "Centraal Meldpunt Identiteitsfraude helps victims, after a police report.", "https://www.rijksoverheid.nl")])
country("BE", "Belgium", [step("be_sow", "Forward suspicious messages", "To suspicious@safeonweb.be.", "https://safeonweb.be", confirm=True)])
country("CH", "Switzerland", [step("ch_bacs", "Know where to report cyber incidents", "BACS online form. For crimes, go to the police.", "https://www.bacs.admin.ch")])
country("AT", "Austria", [step("at_police", "Report identity theft to the police", "Keep screenshots of messages and payments as evidence.", "https://www.bundeskriminalamt.at")])
country("SE", "Sweden", [
    step("se_block", "Block your personal number at the credit agency", "If someone ran credit checks in your name.", "https://polisen.se"),
    step("se_police", "Save the police number: 114 14", "To report identity fraud.", "https://polisen.se"),
], [])
country("NO", "Norway", [step("no_block", "Set a credit block (kredittsperre)", "Contact the credit reference agencies.", "https://www.datatilsynet.no")])
country("DK", "Denmark", [step("dk_warn", "Add a credit warning (kreditadvarsel) in CPR", "Self-service on borger.dk, from age 15.", "https://www.borger.dk")])
country("FI", "Finland", [step("fi_block", "Think about a credit block (oma luottokielto)", "€19.95 for 2 years, from Asiakastieto.", "https://www.asiakastieto.fi")])
country("MY", "Malaysia", [step("my_997", "Save the National Scam Response Centre: 997", "8 AM to 8 PM daily. Call your bank's 24-hour line too.", "https://nfcc.jpm.gov.my")],
        [line("my_997_l", "NSRC 997", "997", None, "https://nfcc.jpm.gov.my")])
country("ID", "Indonesia", [step("id_nik", "Check numbers registered to your NIK", "On ceknomor.komdigi.go.id.", "https://www.komdigi.go.id", confirm=True)])
country("PK", "Pakistan", [step("pk_668", "Check SIMs registered on your CNIC", "PTA's SIM Information System 668.", "https://www.pta.gov.pk", confirm=True)])
country("BD", "Bangladesh", note=True)
country("LK", "Sri Lanka", [step("lk_cert", "Save Sri Lanka CERT's hotline: 101", "Report scams at cert.gov.lk.", "https://www.cert.gov.lk")],
        [line("lk_cert_l", "Sri Lanka CERT", "101", "https://www.cert.gov.lk", "https://www.cert.gov.lk")])
country("AE", "United Arab Emirates", [step("ae_ecrime", "Know where to report cybercrime", "eCrimes in the MoI UAE app, ecrime.ae in Dubai, or Aman in Abu Dhabi.", "https://u.ae")])
country("SA", "Saudi Arabia", [step("sa_330", "Forward fraud texts to 330330", "Free reporting service.", "https://www.spa.gov.sa")])
country("QA", "Qatar", [step("qa_metrash", "Know where to report crimes", "Metrash2, under Communicate with Us.", "https://hukoomi.gov.qa")])
country("KW", "Kuwait", [step("kw_cyber", "Save the cyber crime line: 97283939", "Phone or WhatsApp, treated confidentially.", "https://www.moi.gov.kw")],
        [])
country("BH", "Bahrain", note=True)
country("OM", "Oman", note=True)
country("JO", "Jordan", [step("jo_cyber", "Know how to reach the Anti-Cyber Crimes Unit", "196, ext. 812594, or cyber.crimes@psd.gov.jo.", "https://www.psd.gov.jo")])
country("IL", "Israel", note=True)
country("TR", "Turkey", [step("tr_lines", "Check mobile lines in your name", "e-Devlet: Mobil Hat Sorgulama.", "https://www.turkiye.gov.tr")])
country("EG", "Egypt", note=True)

COMMON = [("g2", "Two-step login for Google"), ("wa", "Two-step login for WhatsApp"), ("bk", "Two-step login for your bank app"),
          ("pm", "Use a password manager"), ("fmd", "Turn on Find My Device")]
GENERIC_HELP = ["Call your bank using the number on your card.", "Change the password of any account you think was used.",
                "Report it to the police or the helpline below.", "Keep screenshots of messages and payments."]
