package com.crylo.mandi.core

// Districts of Odisha, the north-east, Jammu and Kashmir, Ladakh and the Andamans, in Hindi.
// Hindi only: the app has no names in these states' own languages (Odia, Assamese, Bodo,
// Kashmiri, Dogri, Ladakhi, the Naga, Mizo, Khasi and Garo languages), so a reader here who
// picked an Indian language reads Hindi, and Hindi is what the app shows them for commodities
// too. See DistrictNames for the layout and why.

internal val EAST_DISTRICTS: Map<String, List<District>> = mapOf(
    "Odisha" to odisha(),
    "Assam" to assam(),
    "Arunachal Pradesh" to arunachalPradesh(),
    "Manipur" to manipur(),
    "Meghalaya" to meghalaya(),
    "Mizoram" to mizoram(),
    "Nagaland" to nagaland(),
    "Sikkim" to sikkim(),
    "Jammu and Kashmir" to jammuAndKashmir(),
    "Ladakh" to ladakh(),
    "Andaman and Nicobar" to andamanAndNicobar(),
)

// Odisha: 30 districts. The data keeps the older English spellings (Balasore, Bolangir, Sonepur),
// and the official Odia-based ones are aliases.
private fun odisha() = listOf(
    h("Angul", "अंगुल", "Anugul"),
    h("Balasore", "बालेश्वर", "Baleshwar", "Baleswar"), // unsure: Hindi papers write both बालेश्वर and बालासोर
    h("Bargarh", "बरगढ़", "Baragarh"),
    h("Bhadrak", "भद्रक"),
    h("Bolangir", "बलांगीर", "Balangir"),
    h("Boudh", "बौध", "Baudh"), // unsure: also written बौद्ध
    h("Cuttack", "कटक"),
    h("Deogarh", "देवगढ़", "Debagarh", "Deogarh(Debagarh)"),
    h("Dhenkanal", "ढेंकानाल"),
    h("Gajapati", "गजपति"),
    h("Ganjam", "गंजाम"),
    h("Jagatsinghpur", "जगतसिंहपुर", "Jagatsingpur", "Jagatsinghapur"),
    h("Jajpur", "जाजपुर", "Jajapur"),
    h("Jharsuguda", "झारसुगुड़ा"),
    h("Kalahandi", "कालाहांडी"),
    h("Kandhamal", "कंधमाल", "Phulbani"),
    h("Kendrapara", "केंद्रपाड़ा", "Kendrapada"),
    h("Keonjhar", "क्योंझर", "Kendujhar"),
    h("Khordha", "खुर्दा", "Khurda", "Khurdha"),
    h("Koraput", "कोरापुट"),
    h("Malkangiri", "मलकानगिरी", "Malkanagiri"),
    h("Mayurbhanja", "मयूरभंज", "Mayurbhanj"),
    h("Nabarangpur", "नबरंगपुर", "Nabarangapur", "Nowrangpur"),
    h("Nayagarh", "नयागढ़"),
    h("Nuapada", "नुआपाड़ा"),
    h("Puri", "पुरी"),
    h("Rayagada", "रायगड़ा"),
    h("Sambalpur", "संबलपुर"),
    h("Sonepur", "सोनपुर", "Subarnapur", "Sonapur"),
    h("Sundergarh", "सुंदरगढ़", "Sundargarh"),
)

// Assam: 35 districts, counting Bajali and Tamulpur (2022).
private fun assam() = listOf(
    h("Bajali", "बजाली"),
    h("Baksa", "बक्सा"),
    h("Barpeta", "बरपेटा"),
    h("Biswanath", "बिश्वनाथ", "Biswanath Chariali"),
    h("Bongaigaon", "बोंगाईगांव"),
    h("Cachar", "कछार"),
    h("Charaideo", "चराइदेव"),
    h("Chirang", "चिरांग"),
    h("Darrang", "दरंग"),
    h("Dhemaji", "धेमाजी"),
    h("Dhubri", "धुबरी"),
    h("Dibrugarh", "डिब्रूगढ़"),
    h("Dima Hasao", "दीमा हसाओ", "North Cachar Hills"),
    h("Goalpara", "ग्वालपाड़ा"),
    h("Golaghat", "गोलाघाट"),
    h("Hailakandi", "हैलाकांडी"),
    h("Hojai", "होजाई"),
    h("Jorhat", "जोरहाट"),
    h("Kamrup", "कामरूप", "Kamrup Rural"),
    h("Kamrup Metropolitan", "कामरूप महानगर", "Kamrup Metro"),
    h("Karbi Anglong", "कार्बी आंगलोंग"),
    // Renamed Sribhumi in 2024. The Hindi is the old name, the one the data still spells; if
    // the data moves to Sribhumi this should become श्रीभूमि.
    h("Karimganj", "करीमगंज", "Sribhumi"),
    h("Kokrajhar", "कोकराझार"),
    h("Lakhimpur", "लखीमपुर", "North Lakhimpur"),
    h("Majuli", "माजुली"),
    h("Morigaon", "मोरीगांव", "Marigaon"),
    h("Nagaon", "नगांव", "Nowgong"),
    h("Nalbari", "नलबाड़ी"),
    h("Sivasagar", "शिवसागर", "Sibsagar"),
    h("Sonitpur", "शोणितपुर"),
    h("South Salmara-Mankachar", "दक्षिण सालमारा-मनकाचर", "South Salmara Mancachar"), // unsure
    h("Tamulpur", "तामुलपुर"),
    h("Tinsukia", "तिनसुकिया"),
    h("Udalguri", "उदालगुड़ी"),
    h("West Karbi Anglong", "पश्चिम कार्बी आंगलोंग"),
)

// Arunachal Pradesh: 28 districts, counting the Itanagar Capital Complex, Keyi Panyor and Bichom
// (2024). Little Hindi writing exists for the newer ones, so many are transliterations.
private fun arunachalPradesh() = listOf(
    h("Anjaw", "अंजाव"),
    h("Bichom", "बिचोम"), // unsure: transliterated
    h("Changlang", "चांगलांग"),
    h("Dibang Valley", "दिबांग घाटी"), // unsure: Hindi papers also write दिबांग वैली
    h("East Kameng", "पूर्वी कामेंग"),
    h("East Siang", "पूर्वी सियांग"),
    h("Itanagar Capital Complex", "ईटानगर राजधानी क्षेत्र", "Itanagar"), // unsure
    h("Kamle", "कमले"), // unsure: transliterated
    h("Keyi Panyor", "केयी पन्योर"), // unsure: transliterated
    h("Kra Daadi", "क्रा दादी"),
    h("Kurung Kumey", "कुरुंग कुमे"),
    h("Leparada", "लेपराडा"), // unsure: transliterated
    h("Lohit", "लोहित"),
    h("Longding", "लोंगडिंग"),
    h("Lower Dibang Valley", "निचली दिबांग घाटी"), // unsure
    h("Lower Siang", "निचला सियांग"), // unsure
    h("Lower Subansiri", "निचला सुबनसिरी"),
    h("Namsai", "नामसाई"),
    h("Pakke-Kessang", "पक्के-केसांग", "Pakke Kessang"), // unsure: transliterated
    h("Papum Pare", "पापुम पारे"),
    h("Shi Yomi", "शि-योमी"), // unsure: transliterated
    h("Siang", "सियांग"),
    h("Tawang", "तवांग"),
    h("Tirap", "तिरप"),
    h("Upper Siang", "ऊपरी सियांग"),
    h("Upper Subansiri", "ऊपरी सुबनसिरी"),
    h("West Kameng", "पश्चिमी कामेंग"),
    h("West Siang", "पश्चिमी सियांग"),
)

// Manipur: 16 districts.
private fun manipur() = listOf(
    h("Bishnupur", "बिष्णुपुर"),
    h("Chandel", "चंदेल"),
    h("Churachandpur", "चुराचांदपुर"),
    h("Imphal East", "इंफाल पूर्व"),
    h("Imphal West", "इंफाल पश्चिम"),
    h("Jiribam", "जिरीबाम"),
    h("Kakching", "ककचिंग"),
    h("Kamjong", "कामजोंग"),
    h("Kangpokpi", "कांगपोकपी"),
    h("Noney", "नोनी"), // unsure: transliterated
    h("Pherzawl", "फेरज़ॉल"), // unsure: transliterated
    h("Senapati", "सेनापति"),
    h("Tamenglong", "तामेंगलोंग"),
    h("Tengnoupal", "तेंगनौपाल"),
    h("Thoubal", "थौबल"),
    h("Ukhrul", "उखरूल"),
)

// Meghalaya: 12 districts. Hindi papers keep "Hills" as हिल्स rather than translate it.
private fun meghalaya() = listOf(
    h("East Garo Hills", "पूर्वी गारो हिल्स"),
    h("East Jaintia Hills", "पूर्वी जयंतिया हिल्स"),
    h("East Khasi Hills", "पूर्वी खासी हिल्स"),
    h("Eastern West Khasi Hills", "पूर्वी पश्चिमी खासी हिल्स"), // unsure
    h("North Garo Hills", "उत्तरी गारो हिल्स"),
    h("Ri Bhoi", "री-भोई", "Ribhoi"),
    h("South Garo Hills", "दक्षिणी गारो हिल्स"),
    h("South West Garo Hills", "दक्षिण-पश्चिमी गारो हिल्स"),
    h("South West Khasi Hills", "दक्षिण-पश्चिमी खासी हिल्स"),
    h("West Garo Hills", "पश्चिमी गारो हिल्स"),
    h("West Jaintia Hills", "पश्चिमी जयंतिया हिल्स"),
    h("West Khasi Hills", "पश्चिमी खासी हिल्स"),
)

// Mizoram: 11 districts. Mizo spellings have sounds Devanagari writes several ways.
private fun mizoram() = listOf(
    h("Aizawl", "आइज़ोल"),
    h("Champhai", "चम्फाई"),
    h("Hnahthial", "ह्नाहथियाल"), // unsure: transliterated
    h("Khawzawl", "खॉज़ॉल"), // unsure: transliterated
    h("Kolasib", "कोलासिब"),
    h("Lawngtlai", "लॉन्गतलाई"), // unsure: transliterated
    h("Lunglei", "लुंगलेई"),
    h("Mamit", "ममित"),
    h("Saiha", "सैहा", "Siaha"),
    h("Saitual", "सैतुअल"), // unsure: transliterated
    h("Serchhip", "सेरछिप"),
)

// Nagaland: 17 districts, counting Meluri (2024). Keys drop the umlauts (Chümoukedima,
// Tseminyü), as the data's ASCII spelling would.
private fun nagaland() = listOf(
    h("Chumoukedima", "चुमौकेदिमा"), // unsure: transliterated
    h("Dimapur", "दीमापुर"),
    h("Kiphire", "किफिरे"),
    h("Kohima", "कोहिमा"),
    h("Longleng", "लोंगलेंग"),
    h("Meluri", "मेलुरी"),
    h("Mokokchung", "मोकोकचुंग"),
    h("Mon", "मोन"),
    h("Niuland", "निउलैंड"), // unsure: transliterated
    h("Noklak", "नोकलाक"),
    h("Peren", "पेरेन"),
    h("Phek", "फेक"),
    h("Shamator", "शामातोर"), // unsure: transliterated
    h("Tseminyu", "त्सेमिन्यु"), // unsure: transliterated
    h("Tuensang", "तुएनसांग"), // unsure: also written त्युएनसांग
    h("Wokha", "वोखा"),
    h("Zunheboto", "ज़ुन्हेबोटो"),
)

// Sikkim: 6 districts. The four old ones were renamed after their towns in 2021, and the data
// may still say East, North, South or West Sikkim, or just the direction.
private fun sikkim() = listOf(
    h("Gangtok", "गंगटोक", "East Sikkim", "East"),
    h("Gyalshing", "ग्यालशिंग", "Geyzing", "West Sikkim", "West"),
    h("Mangan", "मंगन", "North Sikkim", "North"),
    h("Namchi", "नामची", "South Sikkim", "South"),
    h("Pakyong", "पाकयोंग"),
    h("Soreng", "सोरेंग"),
)

// Jammu and Kashmir: 20 districts. Leh and Kargil are under Ladakh since 2019.
private fun jammuAndKashmir() = listOf(
    h("Anantnag", "अनंतनाग"),
    h("Bandipora", "बांदीपोरा", "Bandipore"),
    h("Baramulla", "बारामूला"),
    h("Budgam", "बडगाम", "Badgam"),
    h("Doda", "डोडा"),
    h("Ganderbal", "गांदरबल"),
    h("Jammu", "जम्मू"),
    h("Kathua", "कठुआ"),
    h("Kishtwar", "किश्तवाड़"),
    h("Kulgam", "कुलगाम"),
    h("Kupwara", "कुपवाड़ा"),
    h("Poonch", "पुंछ", "Punch"),
    h("Pulwama", "पुलवामा"),
    h("Rajouri", "राजौरी", "Rajauri"),
    h("Ramban", "रामबन"),
    h("Reasi", "रियासी"),
    h("Samba", "सांबा"),
    h("Shopian", "शोपियां", "Shupiyan"),
    h("Srinagar", "श्रीनगर"),
    h("Udhampur", "उधमपुर"),
)

// Ladakh: Leh and Kargil, plus the five districts announced in 2024, listed so their rows are
// named once they are set up.
private fun ladakh() = listOf(
    h("Changthang", "चांगथांग"), // unsure: announced 2024, not yet set up
    h("Drass", "द्रास", "Dras"), // unsure: announced 2024, not yet set up
    h("Kargil", "कारगिल"),
    h("Leh", "लेह", "Leh Ladakh", "Leh(Ladakh)"),
    h("Nubra", "नुब्रा"), // unsure: announced 2024, not yet set up
    h("Sham", "शाम"), // unsure: announced 2024, not yet set up
    h("Zanskar", "ज़ांस्कर"), // unsure: announced 2024, not yet set up; also written जांस्कर
)

// Andaman and Nicobar: 3 districts.
private fun andamanAndNicobar() = listOf(
    h("Nicobar", "निकोबार", "Nicobars"),
    h("North and Middle Andaman", "उत्तर और मध्य अंडमान", "North & Middle Andaman"),
    h("South Andaman", "दक्षिण अंडमान"),
)
