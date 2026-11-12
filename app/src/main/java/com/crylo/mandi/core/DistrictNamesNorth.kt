package com.crylo.mandi.core

// Districts of Uttar Pradesh, Bihar, Jharkhand, Uttarakhand, Delhi, Chandigarh and Haryana, in
// Hindi, the language of all seven. See DistrictNames for the layout and why.
//
// Where the data spells a district its own way ("Kannuj", "Dehradoon", "Hissar"), that spelling
// is the entry and the official one an alias, so today's rows match on the first try. Hindi
// follows the state governments' spelling, which mostly leaves out the nukta (गाजियाबाद, not
// ग़ाज़ियाबाद), with anusvara rather than chandrabindu (झांसी), as most Hindi papers print it.

internal val NORTH_DISTRICTS: Map<String, List<District>> = mapOf(
    "Uttar Pradesh" to uttarPradesh(),
    "Bihar" to bihar(),
    "Jharkhand" to jharkhand(),
    "Uttarakhand" to uttarakhand(),
    "NCT of Delhi" to delhi(),
    "Chandigarh" to chandigarh(),
    "Haryana" to haryana(),
)

// Uttar Pradesh: 75 districts. Several were renamed and renamed back between 1997 and 2012
// (Kanshiram Nagar is Kasganj, Bhim Nagar is Sambhal), and older rows may use either name.
private fun uttarPradesh() = listOf(
    h("Agra", "आगरा"),
    h("Aligarh", "अलीगढ़"),
    h("Ambedkarnagar", "अंबेडकर नगर"),
    h("Amethi", "अमेठी", "Chhatrapati Shahuji Maharaj Nagar", "CSM Nagar"),
    h("Amroha", "अमरोहा", "Jyotiba Phule Nagar", "J.P. Nagar"),
    h("Auraiya", "औरैया"),
    h("Ayodhya", "अयोध्या", "Faizabad"),
    h("Azamgarh", "आजमगढ़"),
    h("Badaun", "बदायूं", "Budaun"),
    h("Baghpat", "बागपत", "Bagpat"),
    h("Bahraich", "बहराइच"),
    h("Ballia", "बलिया"),
    h("Balrampur", "बलरामपुर"),
    h("Banda", "बांदा"),
    h("Barabanki", "बाराबंकी"),
    h("Bareilly", "बरेली"),
    h("Basti", "बस्ती"),
    h("Bhadohi(Sant Ravi Nagar)", "भदोही", "Bhadohi", "Sant Ravidas Nagar", "Sant Ravidas Nagar Bhadohi"),
    h("Bijnor", "बिजनौर"),
    h("Bulandshahar", "बुलंदशहर", "Bulandshahr"),
    h("Chandauli", "चंदौली"),
    h("Chitrakut", "चित्रकूट", "Chitrakoot"),
    h("Deoria", "देवरिया"),
    h("Etah", "एटा"),
    h("Etawah", "इटावा"),
    h("Farukhabad", "फर्रुखाबाद"),
    h("Fatehpur", "फतेहपुर"),
    h("Firozabad", "फिरोजाबाद"),
    h("Gautam Buddh Nagar", "गौतम बुद्ध नगर", "Gautam Buddha Nagar", "Gautambudh Nagar", "Noida"),
    h("Ghaziabad", "गाजियाबाद"),
    h("Ghazipur", "गाजीपुर"),
    h("Gonda", "गोंडा"),
    h("Gorakhpur", "गोरखपुर"),
    h("Hamirpur", "हमीरपुर"),
    h("Hapur", "हापुड़", "Panchsheel Nagar"),
    h("Hardoi", "हरदोई"),
    h("Hathras", "हाथरस", "Mahamaya Nagar"),
    h("Jalaun (Orai)", "जालौन", "Jalaun", "Orai"),
    h("Jaunpur", "जौनपुर"),
    h("Jhansi", "झांसी"),
    h("Kannuj", "कन्नौज", "Kannauj"),
    h("Kanpur", "कानपुर नगर", "Kanpur Nagar"),
    h("Kanpur Dehat", "कानपुर देहात", "Ramabai Nagar"),
    h("Kasganj", "कासगंज", "Kanshiram Nagar"),
    h("Kaushambi", "कौशांबी"),
    h("Kushinagar", "कुशीनगर", "Padrauna"),
    // The data names this one both "Lakhimpur" and "Khiri (Lakhimpur)"; it is one district.
    h("Lakhimpur", "लखीमपुर खीरी", "Khiri (Lakhimpur)", "Khiri", "Kheri", "Lakhimpur Kheri"),
    h("Lalitpur", "ललितपुर"),
    h("Lucknow", "लखनऊ"),
    h("Maharajganj", "महराजगंज", "Mahrajganj"),
    h("Mahoba", "महोबा"),
    h("Mainpuri", "मैनपुरी"),
    h("Mathura", "मथुरा"),
    h("Mau", "मऊ"),
    h("Meerut", "मेरठ"),
    h("Mirzapur", "मिर्जापुर"),
    h("Moradabad", "मुरादाबाद"),
    h("Muzaffarnagar", "मुजफ्फरनगर"),
    h("Pilibhit", "पीलीभीत"),
    h("Pratapgarh", "प्रतापगढ़"),
    h("Prayagraj", "प्रयागराज", "Allahabad"),
    h("Raebarelli", "रायबरेली"),
    h("Rampur", "रामपुर"),
    h("Saharanpur", "सहारनपुर"),
    h("Sambhal", "संभल", "Bhim Nagar"),
    h("Sant Kabir Nagar", "संत कबीर नगर"),
    h("Shahjahanpur", "शाहजहांपुर"),
    h("Shamli", "शामली", "Prabuddh Nagar"),
    h("Shravasti", "श्रावस्ती"),
    h("Siddharth Nagar", "सिद्धार्थनगर"),
    h("Sitapur", "सीतापुर"),
    h("Sonbhadra", "सोनभद्र"),
    h("Sultanpur", "सुल्तानपुर"),
    h("Unnao", "उन्नाव"),
    h("Varanasi", "वाराणसी", "Banaras", "Benaras"),
)

// Bihar: 38 districts. The data adds the headquarters town after a slash for some
// ("Kaimur/Bhabhua"), so the town is an alias as well.
private fun bihar() = listOf(
    h("Araria", "अररिया"),
    h("Arwal", "अरवल"),
    h("Aurangabad", "औरंगाबाद"),
    h("Banka", "बांका"),
    h("Begusarai", "बेगूसराय"),
    h("Bhagalpur", "भागलपुर"),
    h("Bhojpur", "भोजपुर", "Arrah"),
    h("Buxar", "बक्सर"),
    h("Darbhanga", "दरभंगा"),
    h("East Champaran/ Motihari", "पूर्वी चंपारण", "East Champaran", "Purba Champaran", "Purbi Champaran", "Motihari"),
    h("Gaya", "गया", "Gaya Ji"),
    h("Gopalganj", "गोपालगंज"),
    h("Jamui", "जमुई"),
    h("Jehanabad", "जहानाबाद", "Jahanabad"),
    h("Kaimur/Bhabhua", "कैमूर", "Kaimur", "Bhabhua", "Bhabua", "Kaimur (Bhabua)"),
    h("Katihar", "कटिहार"),
    h("Khagaria", "खगड़िया"),
    h("Kishanganj", "किशनगंज"),
    h("Lakhisarai", "लखीसराय"),
    h("Madhepura", "मधेपुरा"),
    h("Madhubani", "मधुबनी"),
    h("Munger", "मुंगेर", "Monghyr"),
    h("Muzaffarpur", "मुजफ्फरपुर"),
    h("Nalanda", "नालंदा", "Bihar Sharif"),
    h("Nawada", "नवादा"),
    h("Patna", "पटना"),
    h("Purnia", "पूर्णिया", "Purnea"),
    h("Rohtas", "रोहतास", "Sasaram"),
    h("Saharsa", "सहरसा"),
    h("Samastipur", "समस्तीपुर"),
    h("Saran", "सारण", "Chapra", "Chhapra"),
    h("Sheikhpura", "शेखपुरा"),
    h("Sheohar", "शिवहर"),
    h("Sitamarhi", "सीतामढ़ी"),
    h("Siwan", "सीवान"),
    h("Supaul", "सुपौल"),
    h("Vaishali", "वैशाली", "Hajipur"),
    h("West Champaran", "पश्चिमी चंपारण", "Paschim Champaran", "Pashchim Champaran", "Bettiah"),
)

// Jharkhand: 24 districts.
private fun jharkhand() = listOf(
    h("Bokaro", "बोकारो"),
    h("Chatra", "चतरा"),
    h("Deoghar", "देवघर"),
    h("Dhanbad", "धनबाद"),
    h("Dumka", "दुमका"),
    h("East Singhbhum", "पूर्वी सिंहभूम", "Purbi Singhbhum", "East Singhbum", "Jamshedpur"),
    h("Garhwa", "गढ़वा"),
    h("Giridih", "गिरिडीह"),
    h("Godda", "गोड्डा"),
    h("Gumla", "गुमला"),
    h("Hazaribagh", "हजारीबाग", "Hazaribag"),
    h("Jamtara", "जामताड़ा"),
    h("Khunti", "खूंटी"),
    h("Koderma", "कोडरमा"),
    h("Latehar", "लातेहार"),
    h("Lohardaga", "लोहरदगा"),
    h("Pakur", "पाकुड़"),
    h("Palamu", "पलामू", "Palamau", "Daltonganj"),
    h("Ramgarh", "रामगढ़"),
    h("Ranchi", "रांची"),
    h("Sahebganj", "साहिबगंज", "Sahibganj"),
    h("Seraikela Kharsawan", "सरायकेला-खरसावां", "Saraikela Kharsawan", "Seraikela"),
    h("Simdega", "सिमडेगा"),
    h("West Singhbhum", "पश्चिमी सिंहभूम", "Pashchimi Singhbhum", "West Singhbum", "Chaibasa"),
)

// Uttarakhand: 13 districts.
private fun uttarakhand() = listOf(
    h("Almora", "अल्मोड़ा"),
    h("Bageshwar", "बागेश्वर"),
    h("Chamoli", "चमोली"),
    h("Champawat", "चंपावत"),
    h("Dehradoon", "देहरादून", "Dehradun"),
    h("Haridwar", "हरिद्वार", "Hardwar"),
    h("Nanital", "नैनीताल", "Nainital"),
    h("Pauri Garhwal", "पौड़ी गढ़वाल", "Garhwal", "Pauri"),
    h("Pithoragarh", "पिथौरागढ़"),
    h("Rudraprayag", "रुद्रप्रयाग"),
    h("Tehri Garhwal", "टिहरी गढ़वाल", "Tehri"),
    h("Udhamsinghnagar", "ऊधम सिंह नगर"),
    h("Uttarkashi", "उत्तरकाशी"),
)

// Delhi: the 11 revenue districts, plus "Delhi", which is how Agmarknet names the district
// of Azadpur and the other big Delhi markets. The data has also called the state "Delhi".
// Delhi was to be redrawn into 13 districts; their names aren't listed until they're settled.
private fun delhi() = listOf(
    h("Central Delhi", "मध्य दिल्ली", "Central"),
    h("Delhi", "दिल्ली"),
    h("East Delhi", "पूर्वी दिल्ली", "East"),
    h("New Delhi", "नई दिल्ली"),
    h("North Delhi", "उत्तरी दिल्ली", "North"),
    h("North East Delhi", "उत्तर पूर्वी दिल्ली", "North East"),
    h("North West Delhi", "उत्तर पश्चिमी दिल्ली", "North West"),
    h("Shahdara", "शाहदरा"),
    h("South Delhi", "दक्षिणी दिल्ली", "South"),
    h("South East Delhi", "दक्षिण पूर्वी दिल्ली", "South East"),
    h("South West Delhi", "दक्षिण पश्चिमी दिल्ली", "South West"),
    h("West Delhi", "पश्चिमी दिल्ली", "West"),
)

// Chandigarh: a union territory that is one district.
private fun chandigarh() = listOf(
    h("Chandigarh", "चंडीगढ़"),
)

// Haryana: 22 districts, and Hansi, announced as the 23rd.
private fun haryana() = listOf(
    h("Ambala", "अंबाला"),
    h("Bhiwani", "भिवानी"),
    h("Charkhi Dadri", "चरखी दादरी", "Dadri"),
    h("Faridabad", "फरीदाबाद"),
    h("Fatehabad", "फतेहाबाद"),
    h("Gurgaon", "गुरुग्राम", "Gurugram"),
    h("Hansi", "हांसी"), // unsure: announced as a district in 2025; may not exist yet
    h("Hissar", "हिसार"),
    h("Jhajar", "झज्जर"),
    h("Jind", "जींद", "Jeend"),
    h("Kaithal", "कैथल"),
    h("Karnal", "करनाल"),
    h("Kurukshetra", "कुरुक्षेत्र"),
    h("Mahendragarh-Narnaul", "महेंद्रगढ़", "Mahendragarh", "Mohindergarh", "Narnaul"),
    // Renamed Nuh in 2016, and its Hindi name is the new one; the data still says Mewat.
    h("Mewat", "नूंह", "Nuh"),
    h("Palwal", "पलवल"),
    h("Panchkula", "पंचकूला"),
    h("Panipat", "पानीपत"),
    h("Rewari", "रेवाड़ी"),
    h("Rohtak", "रोहतक"),
    h("Sirsa", "सिरसा"),
    h("Sonipat", "सोनीपत", "Sonepat"),
    h("Yamunanagar", "यमुनानगर"),
)
