package com.example.data.local

import com.example.model.BuiltInPropItem
import com.example.model.BuiltInVectorScene
import com.example.model.CharacterCategory
import com.example.model.CharacterPropType
import com.example.model.CharacterTemplate
import com.example.model.FacialHairStyle
import com.example.model.GenderSilhouette
import com.example.model.HeadwearStyle
import com.example.model.OutfitStyle

object BuiltInCatalog {

    val characterTemplates: List<CharacterTemplate> = listOf(
        // ================= 1. INDIAN KISAN & RURAL (18) =================
        ct("kisan_pagdi", "Pagdi Farmer", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFC68652, 0xFF2B2118, 0xFFF4F1EA, 0xFFD65A31, 0xFFE8A838, HeadwearStyle.FARMER_PAGDI, OutfitStyle.DHOTI_GAMCHA, FacialHairStyle.VILLAGE_MUSTACHE, CharacterPropType.SICKLE_PLOUGH, GenderSilhouette.MASCULINE, hasTilak = true),
        ct("kisan_dhoti_gamcha", "Dhoti-Gamcha Kisan", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFB87444, 0xFF221A14, 0xFFFBF8F1, 0xFFC93B2B, 0xFFF2B138, HeadwearStyle.NONE, OutfitStyle.DHOTI_GAMCHA, FacialHairStyle.HANDLEBAR_MUSTACHE, CharacterPropType.SICKLE_PLOUGH, GenderSilhouette.MASCULINE),
        ct("kisan_gramin_mahila", "Gramin Mahila", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFD29362, 0xFF1E1714, 0xFFD94F3D, 0xFFF5B731, 0xFFFFD166, HeadwearStyle.PALLU_HEAD_COVER, OutfitStyle.SAREE_DRAPE, FacialHairStyle.NONE, CharacterPropType.EARTHEN_POT, GenderSilhouette.FEMININE, hasBindi = true),
        ct("kisan_sarpanch", "Sarpanch Ji", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFD59B6A, 0xFFD9DCE0, 0xFFF8F9FA, 0xFF8C5327, 0xFFE6A13C, HeadwearStyle.SARPANCH_TURBAN, OutfitStyle.KURTA_PAJAMA, FacialHairStyle.ROYAL_MUSTACHE, CharacterPropType.PALM_LEAF_SCROLL, GenderSilhouette.MASCULINE, hasGlasses = true, hasTilak = true),
        ct("kisan_gwala", "Gwala (Milkman)", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFC28250, 0xFF241B15, 0xFFEFECE6, 0xFF3E7B52, 0xFFF4C542, HeadwearStyle.FARMER_PAGDI, OutfitStyle.DHOTI_GAMCHA, FacialHairStyle.VILLAGE_MUSTACHE, CharacterPropType.FLUTE_BANSURI, GenderSilhouette.MASCULINE, hasTilak = true),
        ct("kisan_kumhar", "Kumhar (Potter)", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFAC6C3E, 0xFF1F1814, 0xFFE2D4C0, 0xFFA65233, 0xFFD4884A, HeadwearStyle.FARMER_PAGDI, OutfitStyle.DHOTI_GAMCHA, FacialHairStyle.GOATEE, CharacterPropType.EARTHEN_POT, GenderSilhouette.MASCULINE),
        ct("kisan_halwai", "Village Halwai", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFDCA676, 0xFF332924, 0xFFF5EFE6, 0xFFE07A2B, 0xFFF9C74F, HeadwearStyle.NONE, OutfitStyle.KURTA_PAJAMA, FacialHairStyle.HANDLEBAR_MUSTACHE, CharacterPropType.FRYING_PAN, GenderSilhouette.MUSCULAR_GIANT, hasTilak = true),
        ct("kisan_weaver", "Charkha Weaver", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFCD9468, 0xFFE2E4E8, 0xFFF3F1EA, 0xFF5D7A66, 0xFFC9A66B, HeadwearStyle.NONE, OutfitStyle.KURTA_PAJAMA, FacialHairStyle.NONE, CharacterPropType.NONE, GenderSilhouette.SLENDER_MYSTIC, hasGlasses = true),
        ct("kisan_cart_driver", "Bullock Cart Driver", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFB07244, 0xFF261D17, 0xFFEDE6D6, 0xFFB84A27, 0xFFE09F3E, HeadwearStyle.FARMER_PAGDI, OutfitStyle.DHOTI_GAMCHA, FacialHairStyle.VILLAGE_MUSTACHE, CharacterPropType.BATON_WALKIE, GenderSilhouette.MASCULINE),
        ct("kisan_postman", "Village Dakia", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFC98B5A, 0xFF251E19, 0xFFB59E6E, 0xFF7D6B44, 0xFFD94A38, HeadwearStyle.POLICE_PEAK_CAP, OutfitStyle.POLICE_KHAKI, FacialHairStyle.VILLAGE_MUSTACHE, CharacterPropType.PALM_LEAF_SCROLL, GenderSilhouette.MASCULINE),
        ct("kisan_dai_ma", "Gaon Dai Ma", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFC78D60, 0xFFDCE0E6, 0xFF3E787A, 0xFFF2D0A4, 0xFFE8A838, HeadwearStyle.PALLU_HEAD_COVER, OutfitStyle.SAREE_DRAPE, FacialHairStyle.NONE, CharacterPropType.AYURVEDA_MORTAR, GenderSilhouette.FEMININE, hasBindi = true),
        ct("kisan_dairy_woman", "Dairy Mahila", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFCF9162, 0xFF1D1613, 0xFF2E8B57, 0xFFF4A261, 0xFFFFD166, HeadwearStyle.BRAID_BUN_FLOWERS, OutfitStyle.SAREE_DRAPE, FacialHairStyle.NONE, CharacterPropType.EARTHEN_POT, GenderSilhouette.FEMININE, hasBindi = true),
        ct("kisan_harvest_lady", "Fasal Harvester", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFC18050, 0xFF1E1713, 0xFFE76F51, 0xFFF4D35E, 0xFF2A9D8F, HeadwearStyle.PALLU_HEAD_COVER, OutfitStyle.SAREE_DRAPE, FacialHairStyle.NONE, CharacterPropType.SICKLE_PLOUGH, GenderSilhouette.FEMININE, hasBindi = true),
        ct("kisan_panchayat", "Panchayat Elder", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFD69F72, 0xFFEAECEF, 0xFFFDFBF7, 0xFF6B4C35, 0xFFD4A373, HeadwearStyle.SARPANCH_TURBAN, OutfitStyle.DHOTI_GAMCHA, FacialHairStyle.FULL_BEARD, CharacterPropType.NONE, GenderSilhouette.MASCULINE, hasTilak = true),
        ct("kisan_bamboo", "Bamboo Craftsman", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFB87849, 0xFF201813, 0xFFDCC7AA, 0xFF606C38, 0xFFDDA15E, HeadwearStyle.NONE, OutfitStyle.DHOTI_GAMCHA, FacialHairStyle.GOATEE, CharacterPropType.WRENCH_BLUEPRINT, GenderSilhouette.MASCULINE),
        ct("kisan_fisherman", "Koli Fisherman", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFA6663B, 0xFF1A1411, 0xFFF2E8CF, 0xFF219EBC, 0xFFFFB703, HeadwearStyle.MARATHA_PHETA, OutfitStyle.DHOTI_GAMCHA, FacialHairStyle.VILLAGE_MUSTACHE, CharacterPropType.SPEAR_TRISHUL, GenderSilhouette.MASCULINE),
        ct("kisan_tea_picker", "Tea Garden Worker", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFD4976A, 0xFF1D1714, 0xFF40916C, 0xFFE9C46A, 0xFFF4A261, HeadwearStyle.PALLU_HEAD_COVER, OutfitStyle.SAREE_DRAPE, FacialHairStyle.NONE, CharacterPropType.NONE, GenderSilhouette.FEMININE, hasBindi = true),
        ct("kisan_shepherd", "Charwaha Shepherd", CharacterCategory.INDIAN_KISAN_RURAL, 0xFFBE7F52, 0xFF2B221B, 0xFFEDE0D4, 0xFF9C6644, 0xFFE6B89C, HeadwearStyle.RAJASTHANI_SAFA, OutfitStyle.DHOTI_GAMCHA, FacialHairStyle.FULL_BEARD, CharacterPropType.FLUTE_BANSURI, GenderSilhouette.MASCULINE),

        // ================= 2. INDIAN MEN & WOMEN (18) =================
        ct("ind_kurta_man", "Kurta Man", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFD89D6E, 0xFF1F1916, 0xFF2B59C3, 0xFFF8F9FA, 0xFFFFB703, HeadwearStyle.NONE, OutfitStyle.KURTA_PAJAMA, FacialHairStyle.GOATEE, CharacterPropType.NONE, GenderSilhouette.MASCULINE),
        ct("ind_saree_woman", "Saree Woman", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFE0A87A, 0xFF1A1514, 0xFFC9184A, 0xFFFFB703, 0xFFFFD166, HeadwearStyle.BRAID_BUN_FLOWERS, OutfitStyle.SAREE_DRAPE, FacialHairStyle.NONE, CharacterPropType.NONE, GenderSilhouette.FEMININE, hasBindi = true),
        ct("ind_dada_ji", "Dada Ji", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFDAA276, 0xFFE9ECEF, 0xFFF4F1EA, 0xFF8D6E63, 0xFFD4A373, HeadwearStyle.NONE, OutfitStyle.KURTA_PAJAMA, FacialHairStyle.ROYAL_MUSTACHE, CharacterPropType.PALM_LEAF_SCROLL, GenderSilhouette.MASCULINE, hasGlasses = true),
        ct("ind_dadi_ma", "Dadi Ma", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFDCA67A, 0xFFECEFF4, 0xFFF5E6E8, 0xFF9E2A2B, 0xFFE09F3E, HeadwearStyle.PALLU_HEAD_COVER, OutfitStyle.SAREE_DRAPE, FacialHairStyle.NONE, CharacterPropType.KAMANDAL_BEADS, GenderSilhouette.FEMININE, hasBindi = true, hasGlasses = true),
        ct("ind_dulha", "Royal Dulha", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFDCA272, 0xFF1D1714, 0xFFF6E7CB, 0xFFB51724, 0xFFFFD166, HeadwearStyle.SARPANCH_TURBAN, OutfitStyle.SHERWANI_DULHA, FacialHairStyle.ROYAL_MUSTACHE, CharacterPropType.ROYAL_SWORD, GenderSilhouette.MASCULINE, hasTilak = true),
        ct("ind_dulhan", "Bridal Dulhan", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFE5B084, 0xFF1B1513, 0xFFD90429, 0xFFFFC300, 0xFFFFD60A, HeadwearStyle.PALLU_HEAD_COVER, OutfitStyle.LEHENGA_DULHAN, FacialHairStyle.NONE, CharacterPropType.NONE, GenderSilhouette.FEMININE, hasBindi = true),
        ct("ind_punjabi_sardar", "Punjabi Sardar", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFD99E70, 0xFF1A1614, 0xFF1D3557, 0xFFE63946, 0xFFFFB703, HeadwearStyle.SIKH_TURBAN, OutfitStyle.KURTA_PAJAMA, FacialHairStyle.FULL_BEARD, CharacterPropType.NONE, GenderSilhouette.MASCULINE),
        ct("ind_rajasthani_man", "Rajasthani Gentleman", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFD49767, 0xFF211A16, 0xFFF8F9FA, 0xFFFF6B35, 0xFFFFC300, HeadwearStyle.RAJASTHANI_SAFA, OutfitStyle.KURTA_PAJAMA, FacialHairStyle.HANDLEBAR_MUSTACHE, CharacterPropType.NONE, GenderSilhouette.MASCULINE),
        ct("ind_rajasthani_woman", "Rajasthani Ghoomar", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFDFAA7C, 0xFF1D1614, 0xFFFF595E, 0xFFFFCA3A, 0xFF8AC926, HeadwearStyle.PALLU_HEAD_COVER, OutfitStyle.LEHENGA_DULHAN, FacialHairStyle.NONE, CharacterPropType.EARTHEN_POT, GenderSilhouette.FEMININE, hasBindi = true),
        ct("ind_bengali_babu", "Bengali Babu", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFDFAB7E, 0xFF1C1715, 0xFFFDF8F0, 0xFF9E2A2B, 0xFFE09F3E, HeadwearStyle.NONE, OutfitStyle.DHOTI_GAMCHA, FacialHairStyle.ROYAL_MUSTACHE, CharacterPropType.CHALK_BOOK, GenderSilhouette.MASCULINE, hasGlasses = true),
        ct("ind_bengali_woman", "Bengali Saree", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFE5B388, 0xFF181413, 0xFFFAFAFA, 0xFFD90429, 0xFFFFC300, HeadwearStyle.BRAID_BUN_FLOWERS, OutfitStyle.SAREE_DRAPE, FacialHairStyle.NONE, CharacterPropType.NONE, GenderSilhouette.FEMININE, hasBindi = true),
        ct("ind_south_indian_man", "South Indian Mundu", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFB8784A, 0xFF181412, 0xFFFDFBF7, 0xFFE9C46A, 0xFF2A9D8F, HeadwearStyle.NONE, OutfitStyle.DHOTI_GAMCHA, FacialHairStyle.VILLAGE_MUSTACHE, CharacterPropType.NONE, GenderSilhouette.MASCULINE, hasTilak = true),
        ct("ind_south_indian_woman", "Kanjeevaram Lady", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFC8885A, 0xFF171311, 0xFF2A9D8F, 0xFFFFB703, 0xFFE76F51, HeadwearStyle.BRAID_BUN_FLOWERS, OutfitStyle.SAREE_DRAPE, FacialHairStyle.NONE, CharacterPropType.NONE, GenderSilhouette.FEMININE, hasBindi = true),
        ct("ind_youth_boy", "Modern Youth Boy", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFD99E70, 0xFF1E1917, 0xFF3A86FF, 0xFF1D3557, 0xFFFFBE0B, HeadwearStyle.NONE, OutfitStyle.CASUAL_HOODIE, FacialHairStyle.NONE, CharacterPropType.LAPTOP_TABLET, GenderSilhouette.MASCULINE),
        ct("ind_youth_girl", "Modern Youth Girl", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFE2AE82, 0xFF241B17, 0xFFFF006E, 0xFF3A86FF, 0xFFFFBE0B, HeadwearStyle.NONE, OutfitStyle.CASUAL_HOODIE, FacialHairStyle.NONE, CharacterPropType.LAPTOP_TABLET, GenderSilhouette.FEMININE),
        ct("ind_marathi_woman", "Marathi Nauvari", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFD99F72, 0xFF1C1614, 0xFF6A040F, 0xFFFFBA08, 0xFF2D6A4F, HeadwearStyle.BRAID_BUN_FLOWERS, OutfitStyle.SAREE_DRAPE, FacialHairStyle.NONE, CharacterPropType.NONE, GenderSilhouette.FEMININE, hasBindi = true),
        ct("ind_kashmiri", "Kashmiri Pheran", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFEBC09C, 0xFF2A211C, 0xFF6D2E46, 0xFFA26769, 0xFFE8C547, HeadwearStyle.SUFI_CAP, OutfitStyle.KURTA_PAJAMA, FacialHairStyle.FULL_BEARD, CharacterPropType.NONE, GenderSilhouette.MASCULINE),
        ct("ind_gujarati", "Gujarati Garba", CharacterCategory.INDIAN_MEN_WOMEN, 0xFFDCAA7C, 0xFF1B1614, 0xFFF77F00, 0xFF003049, 0xFFFCBF49, HeadwearStyle.MARATHA_PHETA, OutfitStyle.KURTA_PAJAMA, FacialHairStyle.HANDLEBAR_MUSTACHE, CharacterPropType.NONE, GenderSilhouette.MASCULINE),

        // ================= 3. KING, QUEEN & MYTHOLOGY (18) =================
        ct("king_maharaja", "Maharaja", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFD99E6E, 0xFF1C1714, 0xFF9B2226, 0xFFFFB703, 0xFFFFD166, HeadwearStyle.ROYAL_CROWN_MUKUT, OutfitStyle.ROYAL_ARMOR_CAPE, FacialHairStyle.ROYAL_MUSTACHE, CharacterPropType.ROYAL_SWORD, GenderSilhouette.MASCULINE, hasTilak = true),
        ct("king_samrat", "Samrat Chakravarti", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFD49666, 0xFF191513, 0xFF5A189A, 0xFFFFD166, 0xFF00E5FF, HeadwearStyle.ROYAL_CROWN_MUKUT, OutfitStyle.ROYAL_ARMOR_CAPE, FacialHairStyle.HANDLEBAR_MUSTACHE, CharacterPropType.MACE_GADA, GenderSilhouette.MUSCULAR_GIANT, hasTilak = true),
        ct("king_yuvraj", "Yuvraj Prince", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFE0A97B, 0xFF1D1714, 0xFF0077B6, 0xFFFFB703, 0xFF90E0EF, HeadwearStyle.ROYAL_CROWN_MUKUT, OutfitStyle.SHERWANI_DULHA, FacialHairStyle.NONE, CharacterPropType.BOW_ARROW, GenderSilhouette.MASCULINE, hasTilak = true),
        ct("king_maharani", "Maharani", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFE6B48A, 0xFF191412, 0xFF800F2F, 0xFFFFC300, 0xFFFFD60A, HeadwearStyle.QUEEN_TIARA, OutfitStyle.QUEEN_LEHENGA, FacialHairStyle.NONE, CharacterPropType.NONE, GenderSilhouette.FEMININE, hasBindi = true),
        ct("king_rajkumari", "Rajkumari Princess", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFE9BA90, 0xFF1F1815, 0xFFFF4D6D, 0xFFFFD166, 0xFF06D6A0, HeadwearStyle.QUEEN_TIARA, OutfitStyle.QUEEN_LEHENGA, FacialHairStyle.NONE, CharacterPropType.FLUTE_BANSURI, GenderSilhouette.FEMININE, hasBindi = true),
        ct("king_senapati", "Senapati Commander", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFC78655, 0xFF1A1512, 0xFF3D405B, 0xFFD4A373, 0xFFE63946, HeadwearStyle.WARRIOR_HELMET, OutfitStyle.ROYAL_ARMOR_CAPE, FacialHairStyle.FULL_BEARD, CharacterPropType.SPEAR_TRISHUL, GenderSilhouette.MUSCULAR_GIANT, hasTilak = true),
        ct("king_chanakya", "Acharya Chanakya", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFD9A377, 0xFFE2E5EA, 0xFFF4EFE6, 0xFFC97B36, 0xFFE9C46A, HeadwearStyle.MONK_SHAVED, OutfitStyle.SAFFRON_ROBE, FacialHairStyle.NONE, CharacterPropType.PALM_LEAF_SCROLL, GenderSilhouette.SLENDER_MYSTIC, hasTilak = true),
        ct("king_rajguru", "Raj Guru", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFDCAA7F, 0xFFECEEF2, 0xFFF77F00, 0xFFFFD166, 0xFF9B2226, HeadwearStyle.NONE, OutfitStyle.SAFFRON_ROBE, FacialHairStyle.RISHI_LONG_BEARD, CharacterPropType.KAMANDAL_BEADS, GenderSilhouette.SLENDER_MYSTIC, hasTilak = true),
        ct("king_guard", "Darbar Dwarpal", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFBA7A4B, 0xFF1F1915, 0xFF6C757D, 0xFFB51724, 0xFFFFC300, HeadwearStyle.WARRIOR_HELMET, OutfitStyle.ROYAL_ARMOR_CAPE, FacialHairStyle.HANDLEBAR_MUSTACHE, CharacterPropType.SPEAR_TRISHUL, GenderSilhouette.MUSCULAR_GIANT),
        ct("king_archer", "Dhanurdhar Warrior", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFD49668, 0xFF1B1614, 0xFF2D6A4F, 0xFFFFB703, 0xFFE76F51, HeadwearStyle.ROYAL_CROWN_MUKUT, OutfitStyle.ROYAL_ARMOR_CAPE, FacialHairStyle.NONE, CharacterPropType.BOW_ARROW, GenderSilhouette.MASCULINE, hasTilak = true),
        ct("king_gada", "Gada Veera", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFC98758, 0xFF181412, 0xFFE07A2B, 0xFFFFC300, 0xFF9B2226, HeadwearStyle.ROYAL_CROWN_MUKUT, OutfitStyle.ROYAL_ARMOR_CAPE, FacialHairStyle.HANDLEBAR_MUSTACHE, CharacterPropType.MACE_GADA, GenderSilhouette.MUSCULAR_GIANT, hasTilak = true),
        ct("king_dancer", "Raj Nartaki", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFE3B084, 0xFF191412, 0xFF7209B7, 0xFFFFBE0B, 0xFFFF006E, HeadwearStyle.QUEEN_TIARA, OutfitStyle.QUEEN_LEHENGA, FacialHairStyle.NONE, CharacterPropType.NONE, GenderSilhouette.FEMININE, hasBindi = true),
        ct("king_mantri", "Maha Mantri", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFD99E70, 0xFFCFD4DC, 0xFF1D3557, 0xFFFFC300, 0xFFE63946, HeadwearStyle.SARPANCH_TURBAN, OutfitStyle.SHERWANI_DULHA, FacialHairStyle.ROYAL_MUSTACHE, CharacterPropType.PALM_LEAF_SCROLL, GenderSilhouette.MASCULINE),
        ct("king_maratha", "Maratha Sardar", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFCE8F60, 0xFF1E1714, 0xFFF4F1EA, 0xFFE85D04, 0xFFFFBA08, HeadwearStyle.MARATHA_PHETA, OutfitStyle.ROYAL_ARMOR_CAPE, FacialHairStyle.HANDLEBAR_MUSTACHE, CharacterPropType.ROYAL_SWORD, GenderSilhouette.MASCULINE, hasTilak = true),
        ct("king_chariot", "Rathi Prince", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFD99D6F, 0xFF1B1614, 0xFF005F73, 0xFFEE9B00, 0xFF94D2BD, HeadwearStyle.ROYAL_CROWN_MUKUT, OutfitStyle.ROYAL_ARMOR_CAPE, FacialHairStyle.NONE, CharacterPropType.BOW_ARROW, GenderSilhouette.MASCULINE),
        ct("king_messenger", "Shahi Doot", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFC58758, 0xFF201814, 0xFF457B9D, 0xFFF1FAEE, 0xFFE63946, HeadwearStyle.MARATHA_PHETA, OutfitStyle.KURTA_PAJAMA, FacialHairStyle.GOATEE, CharacterPropType.PALM_LEAF_SCROLL, GenderSilhouette.MASCULINE),
        ct("king_veena", "Vidushi Devi", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFE7B88E, 0xFF191412, 0xFFFDFBF7, 0xFFFFB703, 0xFFFB8500, HeadwearStyle.QUEEN_TIARA, OutfitStyle.SAREE_DRAPE, FacialHairStyle.NONE, CharacterPropType.FLUTE_BANSURI, GenderSilhouette.FEMININE, hasBindi = true),
        ct("king_empress", "Veerangana Rani", CharacterCategory.KING_QUEEN_MYTHOLOGY, 0xFFE1AA7D, 0xFF1B1512, 0xFFB51724, 0xFFFFB703, 0xFF3D405B, HeadwearStyle.MARATHA_PHETA, OutfitStyle.ROYAL_ARMOR_CAPE, FacialHairStyle.NONE, CharacterPropType.ROYAL_SWORD, GenderSilhouette.FEMININE, hasBindi = true),

        // ================= 4. BHOOT, RAKSHAS & FANTASY (18) =================
        ct("fant_maha_rakshas", "Maha Rakshas", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFF5A7D4C, 0xFF1A1014, 0xFF2B1B2E, 0xFF9E1B32, 0xFFFF4D00, HeadwearStyle.RAKSHAS_HORNS, OutfitStyle.RAKSHAS_ARMOR, FacialHairStyle.FANGS_TUSKS, CharacterPropType.MACE_GADA, GenderSilhouette.MUSCULAR_GIANT),
        ct("fant_krodhi_asura", "Krodhi Asura", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFF9C2C2C, 0xFF150C0C, 0xFF1F1724, 0xFFFF9F1C, 0xFFFF0054, HeadwearStyle.RAKSHAS_HORNS, OutfitStyle.RAKSHAS_ARMOR, FacialHairStyle.FANGS_TUSKS, CharacterPropType.SPEAR_TRISHUL, GenderSilhouette.MUSCULAR_GIANT),
        ct("fant_tadaka", "Tadaka", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFF6B4E71, 0xFF1A1121, 0xFF2E1E3B, 0xFF9B1D4A, 0xFFFFBE0B, HeadwearStyle.WITCH_DISHEVELED, OutfitStyle.RAKSHAS_ARMOR, FacialHairStyle.FANGS_TUSKS, CharacterPropType.LANTERN_SKULL, GenderSilhouette.FEMININE),
        ct("fant_bhoot_white", "Floating White Bhoot", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFFEAF2F8, 0xFFD0DCE5, 0xFFF4FAFF, 0xFFB8D4E8, 0xFF00E5FF, HeadwearStyle.GHOST_DRAPE, OutfitStyle.GHOST_SHROUD, FacialHairStyle.NONE, CharacterPropType.LANTERN_SKULL, GenderSilhouette.SPECTRAL),
        ct("fant_chudail", "Chudail", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFF9EAAB8, 0xFF0D0E12, 0xFFEDF2F4, 0xFF8D99AE, 0xFFEF233C, HeadwearStyle.WITCH_DISHEVELED, OutfitStyle.GHOST_SHROUD, FacialHairStyle.FANGS_TUSKS, CharacterPropType.LANTERN_SKULL, GenderSilhouette.SPECTRAL),
        ct("fant_skeleton", "Kankal Skeleton", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFFECE6D8, 0xFF2B2D42, 0xFF1A1B26, 0xFFECE6D8, 0xFF00F5D4, HeadwearStyle.NONE, OutfitStyle.SKELETON_BONES, FacialHairStyle.NONE, CharacterPropType.LANTERN_SKULL, GenderSilhouette.SLENDER_MYSTIC),
        ct("fant_yamraj", "Yamraj", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFF4A6FA5, 0xFF141824, 0xFF1B192B, 0xFFFFB703, 0xFFFB5607, HeadwearStyle.ROYAL_CROWN_MUKUT, OutfitStyle.RAKSHAS_ARMOR, FacialHairStyle.HANDLEBAR_MUSTACHE, CharacterPropType.MACE_GADA, GenderSilhouette.MUSCULAR_GIANT),
        ct("fant_alien", "Cosmic Alien", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFF5CE1A4, 0xFF0F2B21, 0xFF1C2541, 0xFF00E5FF, 0xFFFF007F, HeadwearStyle.ROBOT_ANTENNA, OutfitStyle.SPACESUIT, FacialHairStyle.NONE, CharacterPropType.ROCKET_MODEL, GenderSilhouette.SLENDER_MYSTIC),
        ct("fant_daitya", "Daitya Warrior", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFF4E598C, 0xFF151828, 0xFF2B2D42, 0xFFD90429, 0xFFFFB703, HeadwearStyle.RAKSHAS_HORNS, OutfitStyle.RAKSHAS_ARMOR, FacialHairStyle.FANGS_TUSKS, CharacterPropType.ROYAL_SWORD, GenderSilhouette.MUSCULAR_GIANT),
        ct("fant_pisach", "Shadow Pisach", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFF5E548E, 0xFF100E18, 0xFF231942, 0xFF9F86C0, 0xFFE0B1CB, HeadwearStyle.WITCH_DISHEVELED, OutfitStyle.GHOST_SHROUD, FacialHairStyle.FANGS_TUSKS, CharacterPropType.NONE, GenderSilhouette.SPECTRAL),
        ct("fant_yaksha", "Yaksha Guardian", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFFD4A373, 0xFF1E1916, 0xFF606C38, 0xFFFFB703, 0xFF2CE59B, HeadwearStyle.ROYAL_CROWN_MUKUT, OutfitStyle.RAKSHAS_ARMOR, FacialHairStyle.FULL_BEARD, CharacterPropType.MACE_GADA, GenderSilhouette.MUSCULAR_GIANT),
        ct("fant_vampire", "Night Vampire", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFFDCE1E9, 0xFF141418, 0xFF1E1B24, 0xFF9B0020, 0xFFFF4D6D, HeadwearStyle.NONE, OutfitStyle.ROYAL_ARMOR_CAPE, FacialHairStyle.FANGS_TUSKS, CharacterPropType.NONE, GenderSilhouette.MASCULINE),
        ct("fant_phantom", "Blue Phantom", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFF8ECAE6, 0xFF023047, 0xFF219EBC, 0xFF00E5FF, 0xFFFFFFFF, HeadwearStyle.GHOST_DRAPE, OutfitStyle.GHOST_SHROUD, FacialHairStyle.NONE, CharacterPropType.NONE, GenderSilhouette.SPECTRAL),
        ct("fant_djinn", "Fire Djinn", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFFFF7B54, 0xFF2A0909, 0xFF9B2226, 0xFFFFB703, 0xFF00E5FF, HeadwearStyle.SIKH_TURBAN, OutfitStyle.RAKSHAS_ARMOR, FacialHairStyle.GOATEE, CharacterPropType.LANTERN_SKULL, GenderSilhouette.MUSCULAR_GIANT),
        ct("fant_golem", "Stone Golem", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFF8D99AE, 0xFF4A4E69, 0xFF6C757D, 0xFF2B2D42, 0xFFFF9F1C, HeadwearStyle.NONE, OutfitStyle.RAKSHAS_ARMOR, FacialHairStyle.NONE, CharacterPropType.MACE_GADA, GenderSilhouette.MUSCULAR_GIANT),
        ct("fant_werewolf", "Forest Wolfman", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFF6D594A, 0xFF2B2118, 0xFF3D342C, 0xFF8D6E63, 0xFFFFB703, HeadwearStyle.RAKSHAS_HORNS, OutfitStyle.RAKSHAS_ARMOR, FacialHairStyle.FULL_BEARD, CharacterPropType.NONE, GenderSilhouette.MUSCULAR_GIANT),
        ct("fant_witch", "Tantrik Sorceress", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFFC59B76, 0xFF141118, 0xFF240046, 0xFFFF006E, 0xFFFFBE0B, HeadwearStyle.WITCH_DISHEVELED, OutfitStyle.QUEEN_LEHENGA, FacialHairStyle.NONE, CharacterPropType.LANTERN_SKULL, GenderSilhouette.FEMININE),
        ct("fant_guardian", "Patal Guard", CharacterCategory.BHOOT_RAKSHAS_FANTASY, 0xFF708D81, 0xFF141A18, 0xFF001427, 0xFFBF0603, 0xFFF4D58D, HeadwearStyle.WARRIOR_HELMET, OutfitStyle.RAKSHAS_ARMOR, FacialHairStyle.FANGS_TUSKS, CharacterPropType.SPEAR_TRISHUL, GenderSilhouette.MUSCULAR_GIANT),

        // ================= 5. SPIRITUAL & AYURVEDA (18) =================
        ct("spir_ayurveda_rishi", "Ayurveda Rishi", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFD8A074, 0xFFEAECEF, 0xFFFF8811, 0xFFF4D35E, 0xFF2CE59B, HeadwearStyle.NONE, OutfitStyle.SAFFRON_ROBE, FacialHairStyle.RISHI_LONG_BEARD, CharacterPropType.AYURVEDA_MORTAR, GenderSilhouette.SLENDER_MYSTIC, hasTilak = true),
        ct("spir_female_yogi", "Female Yogi", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFE0AC82, 0xFF1D1714, 0xFFF77F00, 0xFFFFD166, 0xFF2A9D8F, HeadwearStyle.BRAID_BUN_FLOWERS, OutfitStyle.SAFFRON_ROBE, FacialHairStyle.NONE, CharacterPropType.KAMANDAL_BEADS, GenderSilhouette.FEMININE, hasTilak = true),
        ct("spir_vedic_pandit", "Vedic Pandit", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFDDA77B, 0xFF221C18, 0xFFF8F9FA, 0xFFE63946, 0xFFFFB703, HeadwearStyle.MONK_SHAVED, OutfitStyle.DHOTI_GAMCHA, FacialHairStyle.NONE, CharacterPropType.PALM_LEAF_SCROLL, GenderSilhouette.MASCULINE, hasTilak = true),
        ct("spir_buddhist_monk", "Buddhist Monk", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFD69E72, 0xFF4A3B32, 0xFF9B2226, 0xFFEE9B00, 0xFFFFD166, HeadwearStyle.MONK_SHAVED, OutfitStyle.MONK_ROBE, FacialHairStyle.NONE, CharacterPropType.KAMANDAL_BEADS, GenderSilhouette.SLENDER_MYSTIC),
        ct("spir_sufi_saint", "Sufi Saint", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFD9A175, 0xFFE2E5EC, 0xFFF4F1EA, 0xFF2D6A4F, 0xFFE9C46A, HeadwearStyle.SUFI_CAP, OutfitStyle.KURTA_PAJAMA, FacialHairStyle.RISHI_LONG_BEARD, CharacterPropType.KAMANDAL_BEADS, GenderSilhouette.SLENDER_MYSTIC),
        ct("spir_raj_vaidya", "Raj Vaidya", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFD49B6E, 0xFFDEE2E6, 0xFFFDF0D5, 0xFF2A9D8F, 0xFFE09F3E, HeadwearStyle.SARPANCH_TURBAN, OutfitStyle.KURTA_PAJAMA, FacialHairStyle.FULL_BEARD, CharacterPropType.AYURVEDA_MORTAR, GenderSilhouette.MASCULINE, hasTilak = true),
        ct("spir_sadhu", "Himalayan Sadhu", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFC58A5E, 0xFFE9ECEF, 0xFFFF6D00, 0xFF9B2226, 0xFF00E5FF, HeadwearStyle.NONE, OutfitStyle.SAFFRON_ROBE, FacialHairStyle.RISHI_LONG_BEARD, CharacterPropType.SPEAR_TRISHUL, GenderSilhouette.SLENDER_MYSTIC, hasTilak = true),
        ct("spir_tapasvi", "Tapasvi Muni", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFCF966A, 0xFFD8DEE9, 0xFFF4A261, 0xFFE76F51, 0xFFFFD166, HeadwearStyle.NONE, OutfitStyle.SAFFRON_ROBE, FacialHairStyle.RISHI_LONG_BEARD, CharacterPropType.KAMANDAL_BEADS, GenderSilhouette.SLENDER_MYSTIC, hasTilak = true),
        ct("spir_herb_healer", "Jadi-Buti Healer", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFC68A5C, 0xFF1F1814, 0xFF386641, 0xFFA7C957, 0xFFF2E8CF, HeadwearStyle.NONE, OutfitStyle.DHOTI_GAMCHA, FacialHairStyle.FULL_BEARD, CharacterPropType.AYURVEDA_MORTAR, GenderSilhouette.MASCULINE),
        ct("spir_mantra", "Mantra Acharya", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFDCAA7E, 0xFF2B221D, 0xFFFF9F1C, 0xFFFDFBF7, 0xFFE71D36, HeadwearStyle.NONE, OutfitStyle.SAFFRON_ROBE, FacialHairStyle.GOATEE, CharacterPropType.PALM_LEAF_SCROLL, GenderSilhouette.MASCULINE, hasTilak = true),
        ct("spir_zen", "Zen Meditation Master", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFE3B890, 0xFFE5E9F0, 0xFF4A4E69, 0xFFC9ADA7, 0xFF9A8C98, HeadwearStyle.MONK_SHAVED, OutfitStyle.MONK_ROBE, FacialHairStyle.RISHI_LONG_BEARD, CharacterPropType.NONE, GenderSilhouette.SLENDER_MYSTIC),
        ct("spir_pujari", "Temple Pujari", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFD99E70, 0xFF211A16, 0xFFF8F9FA, 0xFFFF6B35, 0xFFFFD166, HeadwearStyle.MONK_SHAVED, OutfitStyle.DHOTI_GAMCHA, FacialHairStyle.NONE, CharacterPropType.KAMANDAL_BEADS, GenderSilhouette.MASCULINE, hasTilak = true),
        ct("spir_kirtan", "Kirtan Singer", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFD69B6D, 0xFF1E1714, 0xFFFDFBF7, 0xFFFFB703, 0xFFFB8500, HeadwearStyle.NONE, OutfitStyle.KURTA_PAJAMA, FacialHairStyle.NONE, CharacterPropType.FLUTE_BANSURI, GenderSilhouette.MASCULINE, hasTilak = true),
        ct("spir_yogini", "Dhyan Yogini", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFE4B286, 0xFF1D1613, 0xFF2A9D8F, 0xFFE9C46A, 0xFFF4A261, HeadwearStyle.BRAID_BUN_FLOWERS, OutfitStyle.SAREE_DRAPE, FacialHairStyle.NONE, CharacterPropType.NONE, GenderSilhouette.FEMININE, hasBindi = true),
        ct("spir_jyotishi", "Jyotishi Scholar", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFD9A072, 0xFFDFE3E8, 0xFF7209B7, 0xFFFFBE0B, 0xFFFDFBF7, HeadwearStyle.SARPANCH_TURBAN, OutfitStyle.SAFFRON_ROBE, FacialHairStyle.ROYAL_MUSTACHE, CharacterPropType.PALM_LEAF_SCROLL, GenderSilhouette.MASCULINE, hasGlasses = true, hasTilak = true),
        ct("spir_naturopath", "Prakritik Vaidya", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFD59D70, 0xFF2B221D, 0xFF52B788, 0xFFD8F3DC, 0xFF1B4332, HeadwearStyle.NONE, OutfitStyle.KURTA_PAJAMA, FacialHairStyle.FULL_BEARD, CharacterPropType.AYURVEDA_MORTAR, GenderSilhouette.MASCULINE),
        ct("spir_bhajan", "Sant Kabir Style", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFC78B5E, 0xFFECEFF4, 0xFFFDFBF7, 0xFFE07A2B, 0xFFD4A373, HeadwearStyle.SUFI_CAP, OutfitStyle.SAFFRON_ROBE, FacialHairStyle.RISHI_LONG_BEARD, CharacterPropType.KAMANDAL_BEADS, GenderSilhouette.SLENDER_MYSTIC),
        ct("spir_hermit", "Aranya Hermit", CharacterCategory.SPIRITUAL_AYURVEDA, 0xFFCC9164, 0xFFDEE2E6, 0xFF9C6644, 0xFFE6CCB2, 0xFF606C38, HeadwearStyle.NONE, OutfitStyle.SAFFRON_ROBE, FacialHairStyle.RISHI_LONG_BEARD, CharacterPropType.PALM_LEAF_SCROLL, GenderSilhouette.SLENDER_MYSTIC, hasTilak = true),

        // ================= 6. MODERN PROFESSIONS (19) =================
        ct("prof_doctor", "Doctor", CharacterCategory.MODERN_PROFESSIONS, 0xFFDCAA7C, 0xFF1D1816, 0xFFF8F9FA, 0xFF0077B6, 0xFF00E5FF, HeadwearStyle.NONE, OutfitStyle.DOCTOR_COAT, FacialHairStyle.NONE, CharacterPropType.STETHOSCOPE, GenderSilhouette.MASCULINE, hasGlasses = true),
        ct("prof_surgeon", "Surgeon", CharacterCategory.MODERN_PROFESSIONS, 0xFFD69F72, 0xFF1E1917, 0xFF0096C7, 0xFF90E0EF, 0xFF2CE59B, HeadwearStyle.SUFI_CAP, OutfitStyle.NURSE_SCRUBS, FacialHairStyle.NONE, CharacterPropType.STETHOSCOPE, GenderSilhouette.MASCULINE),
        ct("prof_nurse", "Staff Nurse", CharacterCategory.MODERN_PROFESSIONS, 0xFFE2AE82, 0xFF1C1614, 0xFF48CAE4, 0xFFF8F9FA, 0xFFFF4D6D, HeadwearStyle.NONE, OutfitStyle.NURSE_SCRUBS, FacialHairStyle.NONE, CharacterPropType.STETHOSCOPE, GenderSilhouette.FEMININE, hasBindi = true),
        ct("prof_teacher", "School Teacher", CharacterCategory.MODERN_PROFESSIONS, 0xFFDFAA7E, 0xFF211A16, 0xFF4EA8DE, 0xFFF8F9FA, 0xFFFFB703, HeadwearStyle.BRAID_BUN_FLOWERS, OutfitStyle.SAREE_DRAPE, FacialHairStyle.NONE, CharacterPropType.CHALK_BOOK, GenderSilhouette.FEMININE, hasBindi = true, hasGlasses = true),
        ct("prof_professor", "Professor", CharacterCategory.MODERN_PROFESSIONS, 0xFFD8A074, 0xFFE2E6EC, 0xFF3D405B, 0xFFE07A5F, 0xFFF2CC8F, HeadwearStyle.NONE, OutfitStyle.CORPORATE_SUIT, FacialHairStyle.ROYAL_MUSTACHE, CharacterPropType.CHALK_BOOK, GenderSilhouette.MASCULINE, hasGlasses = true),
        ct("prof_isro", "ISRO Scientist", CharacterCategory.MODERN_PROFESSIONS, 0xFFD69E72, 0xFF1E1A18, 0xFFF8F9FA, 0xFFFF6B00, 0xFF0077B6, HeadwearStyle.SCIENTIST_VISOR, OutfitStyle.DOCTOR_COAT, FacialHairStyle.GOATEE, CharacterPropType.ROCKET_MODEL, GenderSilhouette.MASCULINE, hasGlasses = true),
        ct("prof_police", "Police Inspector", CharacterCategory.MODERN_PROFESSIONS, 0xFFC98C5E, 0xFF1B1613, 0xFFB59E6E, 0xFF5C4D2E, 0xFFE63946, HeadwearStyle.POLICE_PEAK_CAP, OutfitStyle.POLICE_KHAKI, FacialHairStyle.HANDLEBAR_MUSTACHE, CharacterPropType.BATON_WALKIE, GenderSilhouette.MUSCULAR_GIANT),
        ct("prof_ips", "Lady IPS Officer", CharacterCategory.MODERN_PROFESSIONS, 0xFFE0AA7D, 0xFF181412, 0xFFB59E6E, 0xFF5C4D2E, 0xFFFFB703, HeadwearStyle.POLICE_PEAK_CAP, OutfitStyle.POLICE_KHAKI, FacialHairStyle.NONE, CharacterPropType.BATON_WALKIE, GenderSilhouette.FEMININE),
        ct("prof_army", "Army Soldier", CharacterCategory.MODERN_PROFESSIONS, 0xFFC68859, 0xFF1A1512, 0xFF386641, 0xFF6A994E, 0xFFA7C957, HeadwearStyle.ARMY_BERET, OutfitStyle.ARMY_CAMO, FacialHairStyle.VILLAGE_MUSTACHE, CharacterPropType.BATON_WALKIE, GenderSilhouette.MUSCULAR_GIANT),
        ct("prof_judge", "Hon'ble Judge", CharacterCategory.MODERN_PROFESSIONS, 0xFFD9A073, 0xFFE5E8EE, 0xFF14161E, 0xFFF8F9FA, 0xFFFFB703, HeadwearStyle.NONE, OutfitStyle.JUDGE_GOWN, FacialHairStyle.FULL_BEARD, CharacterPropType.GAVEL_LAWBOOK, GenderSilhouette.MASCULINE, hasGlasses = true),
        ct("prof_lawyer", "Advocate Lawyer", CharacterCategory.MODERN_PROFESSIONS, 0xFFDCA578, 0xFF1C1715, 0xFF1B1D26, 0xFFFFFFFF, 0xFF00E5FF, HeadwearStyle.NONE, OutfitStyle.JUDGE_GOWN, FacialHairStyle.GOATEE, CharacterPropType.GAVEL_LAWBOOK, GenderSilhouette.MASCULINE),
        ct("prof_ceo", "Tech CEO", CharacterCategory.MODERN_PROFESSIONS, 0xFFE2AD80, 0xFF1D1815, 0xFF1D3557, 0xFF457B9D, 0xFFFF6B4A, HeadwearStyle.NONE, OutfitStyle.CORPORATE_SUIT, FacialHairStyle.GOATEE, CharacterPropType.LAPTOP_TABLET, GenderSilhouette.MASCULINE),
        ct("prof_dev", "Software Developer", CharacterCategory.MODERN_PROFESSIONS, 0xFFDCAA7E, 0xFF1F1A17, 0xFF2B2D42, 0xFF00E5FF, 0xFF2CE59B, HeadwearStyle.NONE, OutfitStyle.CASUAL_HOODIE, FacialHairStyle.NONE, CharacterPropType.LAPTOP_TABLET, GenderSilhouette.MASCULINE, hasGlasses = true),
        ct("prof_anchor", "News Anchor", CharacterCategory.MODERN_PROFESSIONS, 0xFFE5B186, 0xFF1B1513, 0xFF9B2226, 0xFFF8F9FA, 0xFFFFB703, HeadwearStyle.NONE, OutfitStyle.CORPORATE_SUIT, FacialHairStyle.NONE, CharacterPropType.MICROPHONE_MIC, GenderSilhouette.FEMININE),
        ct("prof_chef", "Master Chef", CharacterCategory.MODERN_PROFESSIONS, 0xFFDCA67A, 0xFF231C18, 0xFFF8F9FA, 0xFFE63946, 0xFFFFB703, HeadwearStyle.CHEF_TOQUE, OutfitStyle.CHEF_APRON, FacialHairStyle.HANDLEBAR_MUSTACHE, CharacterPropType.FRYING_PAN, GenderSilhouette.MASCULINE),
        ct("prof_engineer", "Civil Engineer", CharacterCategory.MODERN_PROFESSIONS, 0xFFD19668, 0xFF1D1714, 0xFF3D405B, 0xFFFF9F1C, 0xFFFFD166, HeadwearStyle.HARD_HAT, OutfitStyle.ENGINEER_VEST, FacialHairStyle.VILLAGE_MUSTACHE, CharacterPropType.WRENCH_BLUEPRINT, GenderSilhouette.MASCULINE),
        ct("prof_cricketer", "Star Cricketer", CharacterCategory.MODERN_PROFESSIONS, 0xFFD69C6E, 0xFF191513, 0xFF00509D, 0xFFFF6B00, 0xFFFFD500, HeadwearStyle.CRICKET_HELMET, OutfitStyle.CRICKET_JERSEY, FacialHairStyle.GOATEE, CharacterPropType.CRICKET_BAT, GenderSilhouette.MASCULINE),
        ct("prof_astronaut", "Astronaut", CharacterCategory.MODERN_PROFESSIONS, 0xFFE0AC82, 0xFF1E1916, 0xFFF4F6FA, 0xFFFF6B00, 0xFF00E5FF, HeadwearStyle.ASTRONAUT_HELMET, OutfitStyle.SPACESUIT, FacialHairStyle.NONE, CharacterPropType.ROCKET_MODEL, GenderSilhouette.MASCULINE),
        ct("prof_robot", "AI Robot", CharacterCategory.MODERN_PROFESSIONS, 0xFFAEC2D6, 0xFF3A4A5E, 0xFF2C3E50, 0xFF00E5FF, 0xFF2CE59B, HeadwearStyle.ROBOT_ANTENNA, OutfitStyle.ROBOT_CHASSIS, FacialHairStyle.NONE, CharacterPropType.LAPTOP_TABLET, GenderSilhouette.ROBOTIC)
    )

    val vectorScenes: List<BuiltInVectorScene> = listOf(
        BuiltInVectorScene("village_dawn", "Village Dawn", "Rural", 0xFF1B3B6F, 0xFFFF9E6D, 0xFF5A8F3D, 0xFF2E5A1C, 0xFFFFD166),
        BuiltInVectorScene("mustard_farm", "Sarson Mustard Farm", "Rural", 0xFF3A86FF, 0xFFA2D2FF, 0xFFFFBE0B, 0xFF38B000, 0xFFFF9F1C),
        BuiltInVectorScene("royal_darbar", "Royal Darbar Hall", "Mythology", 0xFF3D0C11, 0xFF8C1C13, 0xFF7F4F24, 0xFF432818, 0xFFFFC300),
        BuiltInVectorScene("ancient_gurukul", "Ancient Gurukul", "Spiritual", 0xFF457B9D, 0xFFF4A261, 0xFF606C38, 0xFF283618, 0xFFDDA15E),
        BuiltInVectorScene("haunted_haveli", "Haunted Haveli Night", "Fantasy", 0xFF0B091A, 0xFF2B1E4A, 0xFF1B2028, 0xFF0E1117, 0xFF00E5FF),
        BuiltInVectorScene("himalaya_ashram", "Himalaya Ashram", "Spiritual", 0xFF1D3557, 0xFFA8DADC, 0xFFE9ECEF, 0xFF495057, 0xFFFF9F1C),
        BuiltInVectorScene("isro_launchpad", "ISRO Launchpad", "Tech", 0xFF03045E, 0xFF0077B6, 0xFF4A4E69, 0xFF22223B, 0xFFFF6B4A),
        BuiltInVectorScene("newsroom_studio", "Live Newsroom", "Modern", 0xFF0B132B, 0xFF1C2541, 0xFF3A506B, 0xFF1C2541, 0xFF00E5FF),
        BuiltInVectorScene("hospital_ot", "Hospital Clinic", "Modern", 0xFFD8F3DC, 0xFFB7E4C7, 0xFF95D5B2, 0xFF52B788, 0xFF0077B6),
        BuiltInVectorScene("courtroom", "High Courtroom", "Modern", 0xFF4A2C2A, 0xFF7F4F24, 0xFF582F0E, 0xFF331E0B, 0xFFFFC300),
        BuiltInVectorScene("cricket_stadium", "Cricket Stadium", "Sports", 0xFF023E8A, 0xFF48CAE4, 0xFF2D6A4F, 0xFF1B4332, 0xFFFFD166),
        BuiltInVectorScene("cosmic_space", "Deep Cosmic Space", "Sci-Fi", 0xFF050510, 0xFF190B33, 0xFF240046, 0xFF10002B, 0xFF00F5D4),
        BuiltInVectorScene("cozy_living_room", "Cozy Home Room", "Indoor", 0xFFFFDDD2, 0xFFFFE5D9, 0xFFD4A373, 0xFFA98467, 0xFFE29578),
        BuiltInVectorScene("temple_courtyard", "Temple Courtyard", "Spiritual", 0xFFFF7B00, 0xFFFFB700, 0xFFC9ADA7, 0xFF9A8C98, 0xFFFFD166),
        BuiltInVectorScene("misty_forest", "Misty Jungle", "Nature", 0xFF1B4332, 0xFF52B788, 0xFF2D6A4F, 0xFF081C15, 0xFF95D5B2),
        BuiltInVectorScene("city_skyline", "Metro City Skyline", "Modern", 0xFF2B2D42, 0xFF8D99AE, 0xFF343A40, 0xFF212529, 0xFFFF6B4A),
        BuiltInVectorScene("kitchen_studio", "Master Kitchen", "Indoor", 0xFFFFF1E6, 0xFFFDE2E4, 0xFFCDB4DB, 0xFF9D8189, 0xFFE63946),
        BuiltInVectorScene("battleground", "Epic Kurukshetra", "Mythology", 0xFF540B0E, 0xFFE09F3E, 0xFF6F4E37, 0xFF3D2B1F, 0xFFFFB703)
    )

    val builtInProps: List<BuiltInPropItem> = buildList {
        val groups = listOf(
            "Rural & Nature" to listOf(
                "🌾" to "Wheat Crop", "🚜" to "Tractor", "🐄" to "Cow", "🐃" to "Buffalo",
                "🌳" to "Banyan Tree", "🌴" to "Palm Tree", "🌻" to "Sunflower", "🌺" to "Hibiscus",
                "🪴" to "Tulsi Pot", "☀️" to "Rising Sun", "🌙" to "Crescent Moon", "⭐" to "Star",
                "☁️" to "Cloud", "🌧️" to "Rain Cloud", "⚡" to "Lightning", "🔥" to "Sacred Fire",
                "💧" to "Water Drop", "🌊" to "River Wave", "⛰️" to "Mountain", "🌈" to "Rainbow",
                "🍂" to "Autumn Leaf", "🍃" to "Neem Leaves", "💐" to "Flower Bouquet", "🪵" to "Wood Log",
                "🪨" to "Boulder", "🎋" to "Bamboo", "🪷" to "Lotus"
            ),
            "Indian & Spiritual" to listOf(
                "🪔" to "Diya Lamp", "🕉️" to "Om Symbol", "☸️" to "Dharma Wheel", "🛕" to "Temple",
                "🕌" to "Dargah", "🏺" to "Matka Pot", "🥁" to "Dholak", "🪘" to "Tabla",
                "🪈" to "Bansuri Flute", "📿" to "Rudraksha Mala", "🥥" to "Coconut", "🥭" to "Mango",
                "🍌" to "Banana", "🫖" to "Chai Kettle", "☕" to "Chai Cup", "🍛" to "Thali Meal",
                "🥟" to "Samosa", "🍬" to "Mithai", "🧈" to "Ghee Pot", "🍯" to "Honey Jar",
                "🌿" to "Ayurveda Herb", "🦚" to "Peacock", "🐘" to "Elephant", "🐎" to "Horse",
                "🦁" to "Lion", "🐅" to "Tiger", "🐍" to "Serpent"
            ),
            "Mythology & Fantasy" to listOf(
                "👑" to "Royal Crown", "⚔️" to "Crossed Swords", "🗡️" to "Talwar", "🛡️" to "Shield",
                "🏹" to "Bow & Arrow", "🔱" to "Trishul", "🪓" to "Parashu Axe", "💀" to "Skull",
                "👻" to "Ghost", "👹" to "Rakshas Mask", "👺" to "Asura Mask", "🦇" to "Bat",
                "🕷️" to "Spider", "🕸️" to "Cobweb", "🔮" to "Crystal Orb", "🪄" to "Magic Wand",
                "✨" to "Magic Sparkle", "💫" to "Aura Ring", "🌪️" to "Whirlwind", "☄️" to "Meteor",
                "🛸" to "UFO", "👽" to "Alien", "🤖" to "Robot", "🐉" to "Dragon",
                "🦄" to "Unicorn", "🦅" to "Garuda Eagle", "🦉" to "Owl"
            ),
            "Tech & Science" to listOf(
                "🚀" to "ISRO Rocket", "🛰️" to "Satellite", "🔭" to "Telescope", "🔬" to "Microscope",
                "🧬" to "DNA Helix", "⚛️" to "Atom", "🧪" to "Test Tube", "🧫" to "Petri Dish",
                "💻" to "Laptop", "📱" to "Smartphone", "🖥️" to "Monitor", "⌨️" to "Keyboard",
                "🎙️" to "Studio Mic", "🎧" to "Headphones", "📷" to "Camera", "🎥" to "Cinema Cam",
                "📺" to "News TV", "📡" to "Radar Dish", "🔋" to "Battery", "💡" to "Idea Bulb",
                "⚙️" to "Gear", "🔧" to "Wrench", "🔨" to "Hammer", "📐" to "Set Square",
                "📊" to "Chart", "📈" to "Growth Graph", "🧠" to "AI Brain"
            ),
            "Professions & Office" to listOf(
                "🩺" to "Stethoscope", "💊" to "Medicine", "🩹" to "Bandage", "🏥" to "Hospital",
                "🚑" to "Ambulance", "🚓" to "Police Car", "🚨" to "Siren", "⚖️" to "Justice Scales",
                "🔨" to "Judge Gavel", "📚" to "Books", "📖" to "Open Book", "✏️" to "Pencil",
                "🖊️" to "Pen", "📝" to "Script Note", "📜" to "Ancient Scroll", "🎓" to "Grad Cap",
                "🏫" to "School", "💼" to "Briefcase", "💰" to "Money Bag", "🪙" to "Gold Coin",
                "💳" to "Card", "🏆" to "Trophy", "🥇" to "Gold Medal", "🏏" to "Cricket Bat",
                "⚽" to "Football", "🎯" to "Target", "🏅" to "Award"
            ),
            "Food & Kitchen" to listOf(
                "🍳" to "Frying Pan", "🍲" to "Curry Pot", "🥘" to "Kadai", "🥗" to "Salad",
                "🍅" to "Tomato", "🥔" to "Potato", "🧅" to "Onion", "🌶️" to "Chilli",
                "🧄" to "Garlic", "🥕" to "Carrot", "🌽" to "Corn", "🍋" to "Lemon",
                "🍎" to "Apple", "🍇" to "Grapes", "🍉" to "Watermelon", "🥛" to "Milk Glass",
                "🍞" to "Bread", "🍰" to "Cake", "🧁" to "Cupcake", "🍦" to "Ice Cream",
                "🍽️" to "Plate", "🥄" to "Spoon", "🔪" to "Chef Knife", "🧂" to "Spice"
            ),
            "Transport & Places" to listOf(
                "🏠" to "Village House", "🏡" to "Cottage", "🏰" to "Fort Palace", "🏢" to "Office Tower",
                "🏛️" to "Court Building", "⛺" to "Camp Tent", "🚂" to "Train", "🚌" to "Bus",
                "🚗" to "Car", "🛺" to "Auto Rickshaw", "🚲" to "Bicycle", "🏍️" to "Motorbike",
                "✈️" to "Airplane", "🚁" to "Helicopter", "⛵" to "Boat", "🚢" to "Ship",
                "🛣️" to "Highway", "🌉" to "Bridge", "🗼" to "Tower", "🏟️" to "Stadium",
                "🗽" to "Monument", "🎪" to "Fair Tent", "🎡" to "Mela Wheel", "🚦" to "Signal"
            ),
            "Expressions &FX" to listOf(
                "💥" to "Boom FX", "💢" to "Anger Vein", "💬" to "Speech Bubble", "💭" to "Thought Cloud",
                "❗" to "Alert!", "❓" to "Question?", "❤️" to "Heart", "💔" to "Broken Heart",
                "🙏" to "Namaste", "👏" to "Clap", "👍" to "Thumbs Up", "👎" to "Thumbs Down",
                "✌️" to "Victory", "💪" to "Power", "👀" to "Eyes", "🎉" to "Confetti",
                "🎊" to "Celebration", "🔔" to "Bell", "📢" to "Megaphone", "🎵" to "Music Note",
                "🎶" to "Melody", "⏳" to "Hourglass", "⏰" to "Alarm", "🎬" to "Clapperboard",
                "🛑" to "Stop", "✅" to "Verified", "⚠️" to "Warning"
            )
        )
        var idx = 0
        for ((cat, items) in groups) {
            for ((glyph, name) in items) {
                add(BuiltInPropItem(id = "prop_${idx++}", name = name, glyph = glyph, category = cat))
            }
        }
    }

    fun findCharacter(templateId: String): CharacterTemplate {
        return characterTemplates.firstOrNull { it.id == templateId } ?: characterTemplates.first()
    }

    fun findScene(sceneId: String): BuiltInVectorScene {
        return vectorScenes.firstOrNull { it.id == sceneId } ?: vectorScenes.first()
    }

    private fun ct(
        id: String,
        name: String,
        category: CharacterCategory,
        skin: Long,
        hair: Long,
        outfit1: Long,
        outfit2: Long,
        accent: Long,
        headwear: HeadwearStyle,
        outfit: OutfitStyle,
        facialHair: FacialHairStyle,
        prop: CharacterPropType,
        silhouette: GenderSilhouette,
        hasBindi: Boolean = false,
        hasGlasses: Boolean = false,
        hasTilak: Boolean = false
    ) = CharacterTemplate(
        id = id,
        name = name,
        category = category,
        skinColorHex = skin,
        hairColorHex = hair,
        outfitPrimaryHex = outfit1,
        outfitSecondaryHex = outfit2,
        accentColorHex = accent,
        headwear = headwear,
        outfit = outfit,
        facialHair = facialHair,
        prop = prop,
        silhouette = silhouette,
        hasBindi = hasBindi,
        hasGlasses = hasGlasses,
        hasTilak = hasTilak
    )
}
