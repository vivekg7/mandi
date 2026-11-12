package com.crylo.mandi.core

// Districts of the southern states, in Hindi and in each state's language. See DistrictNames for the layout and why.

internal val SOUTH_DISTRICTS: Map<String, List<District>> = mapOf(
    "Tamil Nadu" to tamilNadu(),
    "Pondicherry" to pondicherry(),
    "Andhra Pradesh" to andhraPradesh(),
    "Telangana" to telangana(),
    "Karnataka" to karnataka(),
    "Keralam" to keralam(),
    "Lakshadweep" to lakshadweep(),
)

// Tamil Nadu: 38 districts, in Tamil. Agmarknet often writes "Th" where the official name has "T" (Thenkasi,
// Thiruppur), so the official spellings are aliases. Tamil names follow the state government's, which writes a
// leading இ before ர (இராமநாதபுரம்).
private fun tamilNadu() = listOf(
    d("Ariyalur", "अरियलूर", "அரியலூர்"),
    d("Chengalpet", "चेंगलपट्टू", "செங்கல்பட்டு", "Chengalpattu"),
    d("Chennai", "चेन्नई", "சென்னை", "Madras"),
    d("Coimbatore", "कोयंबटूर", "கோயம்புத்தூர்", "Kovai"),
    d("Cuddalore", "कडलूर", "கடலூர்"),
    d("Dharmapuri", "धर्मपुरी", "தருமபுரி"),
    d("Dindigul", "डिंडीगुल", "திண்டுக்கல்"),
    d("Erode", "इरोड", "ஈரோடு"),
    d("Kallakurichi", "कल्लाकुरिची", "கள்ளக்குறிச்சி"),
    d("Kancheepuram", "कांचीपुरम", "காஞ்சிபுரம்", "Kanchipuram"),
    d("Kannyiakumari", "कन्याकुमारी", "கன்னியாகுமரி", "Kanniyakumari", "Kanyakumari"),
    d("Karur", "करूर", "கரூர்"),
    d("Krishnagiri", "कृष्णगिरि", "கிருஷ்ணகிரி"),
    d("Madurai", "मदुरै", "மதுரை"),
    d("Mayiladuthurai", "मयिलादुथुरै", "மயிலாடுதுறை"), // unsure: Hindi; also seen as मयिलाडुतुरै
    d("Nagapattinam", "नागपट्टिनम", "நாகப்பட்டினம்"),
    d("Namakkal", "नामक्कल", "நாமக்கல்"),
    d("Perambalur", "पेरम्बलूर", "பெரம்பலூர்"),
    d("Pudukkottai", "पुदुक्कोट्टई", "புதுக்கோட்டை"), // unsure: Hindi; पुदुकोट्टै is also written
    d("Ramanathapuram", "रामनाथपुरम", "இராமநாதபுரம்", "Ramnad"),
    d("Ranipet", "रानीपेट", "இராணிப்பேட்டை"),
    d("Salem", "सेलम", "சேலம்"),
    d("Sivagangai", "शिवगंगा", "சிவகங்கை", "Sivaganga"),
    d("Thanjavur", "तंजावुर", "தஞ்சாவூர்", "Tanjore"),
    d("The Nilgiris", "नीलगिरि", "நீலகிரி", "Nilgiris"),
    d("Theni", "थेनी", "தேனி"),
    d("Thenkasi", "तेनकासी", "தென்காசி", "Tenkasi"),
    d("Thiruchirappalli", "तिरुचिरापल्ली", "திருச்சிராப்பள்ளி", "Tiruchirappalli", "Trichy", "Tiruchi"),
    d("Thirupathur", "तिरुपत्तूर", "திருப்பத்தூர்", "Tirupattur", "Tirupathur"),
    d("Thiruppur", "तिरुप्पुर", "திருப்பூர்", "Tiruppur"),
    d("Thiruvallur", "तिरुवल्लूर", "திருவள்ளூர்", "Tiruvallur"),
    d("Thiruvannamalai", "तिरुवन्नामलाई", "திருவண்ணாமலை", "Tiruvannamalai"),
    d("Thoothukudi", "तूतुकुडी", "தூத்துக்குடி", "Tuticorin"),
    d("Tirunelveli", "तिरुनेलवेली", "திருநெல்வேலி", "Thirunelveli"),
    d("Tiruvarur", "तिरुवारूर", "திருவாரூர்", "Thiruvarur"),
    d("Vellore", "वेल्लोर", "வேலூர்"),
    d("Villupuram", "विल्लुपुरम", "விழுப்புரம்"),
    d("Virudhunagar", "विरुधुनगर", "விருதுநகர்"),
)

// Puducherry: 4 districts, in Tamil, the territory's main language. Mahe (Malayalam) and Yanam (Telugu) are
// enclaves inside other states, but StateLanguages gives the whole territory Tamil, so they are in Tamil too.
private fun pondicherry() = listOf(
    d("Karaikal", "कराईकल", "காரைக்கால்"),
    d("Mahe", "माहे", "மாஹே"), // unsure: Tamil; local usage is Malayalam മയ്യഴി
    d("Pondicherry", "पुडुचेरी", "புதுச்சேரி", "Puducherry"),
    d("Yanam", "यानम", "ஏனாம்"), // unsure: Tamil spelling
)

// Andhra Pradesh: the 26 districts of 2022, plus those carved out in 2025. Agmarknet keeps some pre-2022
// spellings (Chittor, Vijayanagaram), so the official ones are aliases. Long official names are shortened the way
// the state's own papers do: "SPSR" (Sri Potti Sriramulu) is dropped, and "Dr. B.R." before Ambedkar Konaseema.
private fun andhraPradesh() = listOf(
    d("Alluri Sitharama Raju", "अल्लूरी सीताराम राजू", "అల్లూరి సీతారామరాజు", "Alluri Sitarama Raju", "ASR"),
    d("Anakapally", "अनकापल्ली", "అనకాపల్లి", "Anakapalli"),
    d("Ananthapuramu", "अनंतपुर", "అనంతపురం", "Anantapur", "Anantapuramu", "Ananthapur"),
    d("Annamayya", "अन्नमय्या", "అన్నమయ్య"),
    d("Bapatla", "बापटला", "బాపట్ల"),
    d("Chittor", "चित्तूर", "చిత్తూరు"),
    d("Dr.B.R.A.Konaseema", "आंबेडकर कोनसीमा", "అంబేద్కర్ కోనసీమ", "Konaseema", "Dr. B.R. Ambedkar Konaseema"),
    d("East Godavari", "पूर्वी गोदावरी", "తూర్పు గోదావరి"),
    d("Eluru", "एलुरु", "ఏలూరు"),
    d("Guntur", "गुंटूर", "గుంటూరు"),
    d("Kakinada", "काकीनाडा", "కాకినాడ"),
    d("Krishna", "कृष्णा", "కృష్ణా"),
    d("Kurnool", "कुरनूल", "కర్నూలు"),
    d("Madanapalle", "मदनपल्ले", "మదనపల్లె"), // unsure: a 2025 district; check it was formed under this name
    d("Markapuram", "मार्कापुरम", "మార్కాపురం"),
    d("NTR", "एनटीआर", "ఎన్టీఆర్"),
    d("Nandyal", "नंद्याल", "నంద్యాల"),
    d("Palnadu", "पलनाडु", "పల్నాడు", "Palnad"),
    d("Parvathipuram Manyam", "पार्वतीपुरम मन्यम", "పార్వతీపురం మన్యం", "Parvathipuram", "Manyam"),
    d("Polavaram", "पोलावरम", "పోలవరం"),
    d("Prakasam", "प्रकाशम", "ప్రకాశం"),
    d("SPSR Nellore", "नेल्लोर", "నెల్లూరు", "Nellore", "Sri Potti Sriramulu Nellore"),
    d("Sri Sathya Sai", "श्री सत्य साई", "శ్రీ సత్యసాయి", "Sri Satya Sai"),
    d("Srikakulam", "श्रीकाकुलम", "శ్రీకాకుళం"),
    d("Tirupathi", "तिरुपति", "తిరుపతి", "Tirupati"),
    d("Vijayanagaram", "विजयनगरम", "విజయనగరం", "Vizianagaram", "Vizianagram"),
    d("Visakhapatnam", "विशाखापत्तनम", "విశాఖపట్నం", "Vishakhapatnam", "Vishakapatnam", "Vizag"),
    d("West Godavari", "पश्चिमी गोदावरी", "పశ్చిమ గోదావరి"),
    d("YSR Kadapa", "वाईएसआर कडपा", "వైఎస్ఆర్ కడప", "Kadapa", "Cuddapah", "YSR"),
)

// Telangana: 33 districts. In 2021 Warangal Urban became Hanumakonda and Warangal Rural became Warangal, so each
// old name is an alias of the district that took its place, and plain "Warangal" is the new Warangal.
private fun telangana() = listOf(
    d("Adilabad", "आदिलाबाद", "ఆదిలాబాద్"),
    d("Bhadradri Kothagudem", "भद्राद्री कोठागुडेम", "భద్రాద్రి కొత్తగూడెం", "Bhadradri", "Kothagudem"),
    d("Bhupalapally", "जयशंकर भूपालपल्ली", "జయశంకర్ భూపాలపల్లి", "Jayashankar Bhupalpally", "Bhupalpally"),
    d("Hanumakonda", "हनमकोंडा", "హనుమకొండ", "Hanamkonda", "Warangal Urban"),
    d("Hyderabad", "हैदराबाद", "హైదరాబాద్"),
    d("Jagtial", "जगतियाल", "జగిత్యాల", "Jagitial", "Jagityal"),
    d("Jangaon", "जनगांव", "జనగాం", "Jangoan"),
    d("Jogulamba Gadwal", "जोगुलांबा गदवाल", "జోగులాంబ గద్వాల", "Gadwal"),
    d("Kamareddy", "कामारेड्डी", "కామారెడ్డి"),
    d("Karimnagar", "करीमनगर", "కరీంనగర్"),
    d("Khammam", "खम्मम", "ఖమ్మం"),
    // unsure: Telugu; the government writes కుమ్రంభీం, some papers కొమురం భీం
    d("Komaram Bheem Asifabad", "कोमाराम भीम आसिफाबाद", "కుమ్రం భీం ఆసిఫాబాద్", "Kumuram Bheem Asifabad", "Asifabad"),
    d("Mahabubabad", "महबूबाबाद", "మహబూబాబాద్"),
    d("Mahbubnagar", "महबूबनगर", "మహబూబ్ నగర్", "Mahabubnagar"),
    d("Mancherial", "मंचेरियल", "మంచిర్యాల"),
    d("Medak", "मेदक", "మెదక్"),
    d("Medchal Malkajgiri", "मेडचल मलकाजगिरी", "మేడ్చల్ మల్కాజిగిరి", "Medchal"),
    d("Mulugu", "मुलुगु", "ములుగు"),
    d("Nagarkurnool", "नागरकर्नूल", "నాగర్ కర్నూల్"),
    d("Nalgonda", "नलगोंडा", "నల్గొండ"),
    d("Narayanpet", "नारायणपेट", "నారాయణపేట"),
    d("Nirmal", "निर्मल", "నిర్మల్"),
    d("Nizamabad", "निजामाबाद", "నిజామాబాద్"),
    d("Peddapalli", "पेद्दापल्ली", "పెద్దపల్లి", "Peddapalle"),
    d("Rajanna Siricilla", "राजन्ना सिरसिल्ला", "రాజన్న సిరిసిల్ల", "Rajanna Sircilla", "Sircilla", "Siricilla"),
    d("Ranga Reddy", "रंगारेड्डी", "రంగారెడ్డి"),
    d("Sangareddy", "संगारेड्डी", "సంగారెడ్డి"),
    d("Siddipet", "सिद्दीपेट", "సిద్దిపేట"),
    d("Suryapet", "सूर्यापेट", "సూర్యాపేట"),
    d("Vikarabad", "विकाराबाद", "వికారాబాద్"),
    d("Wanaparthy", "वनपर्ती", "వనపర్తి", "Wanaparthi"),
    d("Warangal", "वारंगल", "వరంగల్", "Warangal Rural"),
    d("Yadadri Bhuvanagiri", "यादाद्री भुवनगिरी", "యాదాద్రి భువనగిరి", "Yadadri"),
)

// Karnataka: 31 districts. The data uses the 2014 Kannada-based names (Belagavi, Shivamogga), so the older
// English ones are aliases. Ramanagara was renamed Bengaluru South in 2025.
private fun karnataka() = listOf(
    d("Bagalkot", "बागलकोट", "ಬಾಗಲಕೋಟೆ", "Bagalkote"),
    d("Ballari", "बल्लारी", "ಬಳ್ಳಾರಿ", "Bellary"),
    d("Belagavi", "बेलगावी", "ಬೆಳಗಾವಿ", "Belgaum"),
    d("Bengaluru Rural", "बेंगलुरु ग्रामीण", "ಬೆಂಗಳೂರು ಗ್ರಾಮಾಂತರ", "Bangalore Rural"),
    d("Bengaluru South", "बेंगलुरु दक्षिण", "ಬೆಂಗಳೂರು ದಕ್ಷಿಣ", "Ramanagara", "Ramanagaram"),
    d("Bengaluru Urban", "बेंगलुरु शहरी", "ಬೆಂಗಳೂರು ನಗರ", "Bangalore", "Bangalore Urban", "Bengaluru"),
    d("Bidar", "बीदर", "ಬೀದರ್"),
    d("Chamarajanagar", "चामराजनगर", "ಚಾಮರಾಜನಗರ", "Chamrajnagar"),
    d("Chikkaballapur", "चिक्कबल्लापुर", "ಚಿಕ್ಕಬಳ್ಳಾಪುರ", "Chikballapur", "Chickballapur"),
    d("Chikkamagaluru", "चिक्कमगलूरु", "ಚಿಕ್ಕಮಗಳೂರು", "Chikmagalur", "Chickmagalur"),
    d("Chitradurga", "चित्रदुर्ग", "ಚಿತ್ರದುರ್ಗ"),
    d("Dakshina Kannada", "दक्षिण कन्नड़", "ದಕ್ಷಿಣ ಕನ್ನಡ", "Mangalore", "Mangaluru", "South Kanara"),
    d("Davangere", "दावणगेरे", "ದಾವಣಗೆರೆ", "Davanagere"),
    d("Dharwad", "धारवाड़", "ಧಾರವಾಡ"),
    d("Gadag", "गदग", "ಗದಗ"),
    d("Hassan", "हासन", "ಹಾಸನ"),
    d("Haveri", "हावेरी", "ಹಾವೇರಿ"),
    d("Kalaburagi", "कलबुर्गी", "ಕಲಬುರಗಿ", "Gulbarga", "Kalburgi"),
    d("Kodagu", "कोडगु", "ಕೊಡಗು", "Coorg"),
    d("Kolar", "कोलार", "ಕೋಲಾರ"),
    d("Koppal", "कोप्पल", "ಕೊಪ್ಪಳ"),
    d("Mandya", "मांड्या", "ಮಂಡ್ಯ"),
    d("Mysuru", "मैसूरु", "ಮೈಸೂರು", "Mysore"),
    d("Raichur", "रायचूर", "ರಾಯಚೂರು"),
    d("Shivamogga", "शिवमोग्गा", "ಶಿವಮೊಗ್ಗ", "Shimoga"),
    d("Tumakuru", "तुमकुरु", "ತುಮಕೂರು", "Tumkur"),
    d("Udupi", "उडुपी", "ಉಡುಪಿ"),
    d("Uttara Kannada", "उत्तर कन्नड़", "ಉತ್ತರ ಕನ್ನಡ", "Karwar", "North Kanara"),
    d("Vijayanagara", "विजयनगर", "ವಿಜಯನಗರ"),
    d("Vijayapura", "विजयपुरा", "ವಿಜಯಪುರ", "Bijapur"),
    d("Yadgir", "यादगीर", "ಯಾದಗಿರಿ", "Yadagiri"),
)

// Keralam: 14 districts. Agmarknet's own spellings (Palakad, Thirssur) come first; the colonial English names
// (Calicut, Trichur, Alleppey) are aliases, since older rows and people still use them.
private fun keralam() = listOf(
    d("Alappuzha", "अलाप्पुझा", "ആലപ്പുഴ", "Alleppey"),
    d("Ernakulam", "एर्नाकुलम", "എറണാകുളം", "Cochin", "Kochi"),
    d("Idukki", "इडुक्की", "ഇടുക്കി"),
    d("Kannur", "कन्नूर", "കണ്ണൂർ", "Cannanore"),
    d("Kasaragod", "कासरगोड", "കാസർകോട്", "Kasargod"),
    d("Kollam", "कोल्लम", "കൊല്ലം", "Quilon"),
    d("Kottayam", "कोट्टायम", "കോട്ടയം"),
    d("Kozhikode(Calicut)", "कोझिकोड", "കോഴിക്കോട്", "Kozhikode", "Calicut"),
    d("Malappuram", "मलप्पुरम", "മലപ്പുറം"),
    d("Palakad", "पलक्कड़", "പാലക്കാട്", "Palghat"),
    d("Pathanamthitta", "पथनमथिट्टा", "പത്തനംതിട്ട"), // unsure: Hindi; पत्तनंतिट्टा is closer to the sound
    d("Thirssur", "त्रिशूर", "തൃശ്ശൂർ", "Thrissur", "Trichur"),
    d("Thiruvananthapuram", "तिरुवनंतपुरम", "തിരുവനന്തപുരം", "Trivandrum"),
    d("Wayanad", "वायनाड", "വയനാട്"),
)

// Lakshadweep: one district, in Malayalam, the islands' main written language.
private fun lakshadweep() = listOf(
    d("Lakshadweep", "लक्षद्वीप", "ലക്ഷദ്വീപ്"),
)
