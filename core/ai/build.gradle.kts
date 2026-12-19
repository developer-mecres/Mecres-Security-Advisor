// On-device AI runtime interface (S13a). The engines (LiteRT classifier, Gemini Nano, Gemma 3 270M)
// plug in behind TextIntelligence once Mecres has trained the model packs; until then NoTextIntelligence.
plugins { alias(libs.plugins.mecres.jvm.library) }
