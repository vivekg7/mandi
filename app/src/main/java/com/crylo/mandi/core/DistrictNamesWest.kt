package com.crylo.mandi.core

// Districts of the western states, Punjab, West Bengal and Tripura, in Hindi and in each state's language.
// See DistrictNames for the layout and why.

internal val WEST_DISTRICTS: Map<String, List<District>> = mapOf(
    "Maharashtra" to maharashtra(),
    "Goa" to goa(),
    "Gujarat" to gujarat(),
    "Dadra and Nagar Haveli and Daman and Diu" to dadraNagarHaveliDamanDiu(),
    "Punjab" to punjab(),
    "West Bengal" to westBengal(),
    "Tripura" to tripura(),
)

// Maharashtra: 36 districts, in Marathi. Hindi writes some of them as Hindi hears them (नासिक, जलगांव), not
// as Marathi spells them (नाशिक, जळगाव), so the two columns differ where the press's do.
// Mumbai is two districts, Mumbai City and Mumbai Suburban. Agmarknet files its Mumbai market under plain
// "Mumbai", which resolves to the city; the suburban district is listed so its own name still has an entry.
private fun maharashtra() = listOf(
    d("Ahilyanagar", "अहिल्यानगर", "अहिल्यानगर", "Ahmednagar", "Ahmadnagar"),
    d("Akola", "अकोला", "अकोला"),
    d("Amarawati", "अमरावती", "अमरावती", "Amravati"),
    d("Beed", "बीड", "बीड", "Bid"),
    d("Bhandara", "भंडारा", "भंडारा"),
    d("Buldhana", "बुलढाणा", "बुलढाणा", "Buldana"),
    d("Chandrapur", "चंद्रपुर", "चंद्रपूर", "Chanda"),
    // Renamed from Aurangabad in 2023; the data may use either.
    d("Chattrapati Sambhajinagar", "छत्रपति संभाजीनगर", "छत्रपती संभाजीनगर", "Aurangabad", "Sambhajinagar"),
    // Renamed from Osmanabad in 2023.
    d("Dharashiv", "धाराशिव", "धाराशिव", "Osmanabad"),
    d("Dhule", "धुले", "धुळे", "Dhulia"),
    d("Gadchiroli", "गढ़चिरौली", "गडचिरोली"),
    d("Gondiya", "गोंदिया", "गोंदिया", "Gondia"),
    d("Hingoli", "हिंगोली", "हिंगोली"),
    d("Jalgaon", "जलगांव", "जळगाव"),
    d("Jalna", "जालना", "जालना"),
    d("Kolhapur", "कोल्हापुर", "कोल्हापूर"),
    d("Latur", "लातूर", "लातूर"),
    d("Mumbai", "मुंबई", "मुंबई", "Mumbai City", "Bombay"),
    d("Mumbai Suburban", "मुंबई उपनगर", "मुंबई उपनगर"),
    d("Nagpur", "नागपुर", "नागपूर"),
    d("Nanded", "नांदेड़", "नांदेड"),
    d("Nandurbar", "नंदुरबार", "नंदुरबार"),
    d("Nashik", "नासिक", "नाशिक", "Nasik"),
    d("Palghar", "पालघर", "पालघर"),
    d("Parbhani", "परभणी", "परभणी"),
    d("Pune", "पुणे", "पुणे", "Poona"),
    d("Raigad", "रायगढ़", "रायगड", "Kolaba"), // unsure: Hindi papers write both रायगढ़ and रायगड
    d("Ratnagiri", "रत्नागिरी", "रत्नागिरी"),
    d("Sangli", "सांगली", "सांगली"),
    d("Satara", "सतारा", "सातारा"),
    d("Sindhudurg", "सिंधुदुर्ग", "सिंधुदुर्ग"),
    d("Solapur", "सोलापुर", "सोलापूर", "Sholapur"),
    d("Thane", "ठाणे", "ठाणे", "Thana"),
    d("Wardha", "वर्धा", "वर्धा"),
    d("Washim", "वाशिम", "वाशिम"),
    d("Yavatmal", "यवतमाल", "यवतमाळ", "Yeotmal"),
)

// Goa: 2 districts, in Marathi, as StateLanguages gives Goa (the app has no Konkani names).
private fun goa() = listOf(
    d("North Goa", "उत्तर गोवा", "उत्तर गोवा"),
    d("South Goa", "दक्षिण गोवा", "दक्षिण गोवा"),
)

// Gujarat: 33 districts, plus Vav-Tharad, split from Banaskantha in 2025. In Gujarati.
private fun gujarat() = listOf(
    d("Ahmedabad", "अहमदाबाद", "અમદાવાદ", "Ahmadabad"),
    d("Amreli", "अमरेली", "અમરેલી"),
    d("Anand", "आणंद", "આણંદ"), // unsure: Hindi also writes आनंद
    d("Aravalli", "अरवल्ली", "અરવલ્લી", "Arvalli"),
    d("Banaskantha", "बनासकांठा", "બનાસકાંઠા"),
    d("Bharuch", "भरूच", "ભરૂચ", "Broach"),
    d("Bhavnagar", "भावनगर", "ભાવનગર"),
    d("Botad", "बोटाद", "બોટાદ"),
    d("Chhota Udaipur", "छोटा उदयपुर", "છોટા ઉદેપુર", "Chhota Udepur", "Chhotaudepur"),
    d("Dahod", "दाहोद", "દાહોદ", "Dohad"),
    d("Dang", "डांग", "ડાંગ", "The Dangs", "Dangs"),
    d("Devbhumi Dwarka", "देवभूमि द्वारका", "દેવભૂમિ દ્વારકા", "Dwarka"),
    d("Gandhinagar", "गांधीनगर", "ગાંધીનગર"),
    d("Gir Somnath", "गिर सोमनाथ", "ગીર સોમનાથ"),
    d("Jamnagar", "जामनगर", "જામનગર"),
    d("Junagadh", "जूनागढ़", "જૂનાગઢ", "Junagarh"),
    d("Kheda", "खेड़ा", "ખેડા", "Kaira"),
    d("Kutch", "कच्छ", "કચ્છ", "Kachchh", "Kachh"),
    d("Mahisagar", "महीसागर", "મહીસાગર"),
    d("Mehsana", "मेहसाणा", "મહેસાણા", "Mahesana"),
    d("Morbi", "मोरबी", "મોરબી", "Morvi"),
    d("Narmada", "नर्मदा", "નર્મદા"),
    d("Navsari", "नवसारी", "નવસારી"),
    d("Panchmahal", "पंचमहल", "પંચમહાલ", "Panch Mahals"),
    d("Patan", "पाटन", "પાટણ"),
    d("Porbandar", "पोरबंदर", "પોરબંદર"),
    d("Rajkot", "राजकोट", "રાજકોટ"),
    d("Sabarkantha", "साबरकांठा", "સાબરકાંઠા"),
    d("Surat", "सूरत", "સુરત"),
    d("Surendranagar", "सुरेंद्रनगर", "સુરેન્દ્રનગર"),
    d("Tapi", "तापी", "તાપી"),
    d("Vadodara", "वडोदरा", "વડોદરા", "Baroda"),
    d("Valsad", "वलसाड", "વલસાડ", "Bulsar"),
    d("Vav-Tharad", "वाव-थराद", "વાવ-થરાદ", "Vav Tharad"), // unsure: new in 2025, spellings not yet settled
)

// Dadra and Nagar Haveli and Daman and Diu: 3 districts, in Gujarati. The two territories merged in 2020,
// and the data may still file them under either old name (see PlaceNames).
private fun dadraNagarHaveliDamanDiu() = listOf(
    d("Dadra and Nagar Haveli", "दादरा और नगर हवेली", "દાદરા અને નગર હવેલી", "Dadra Nagar Haveli"),
    d("Daman", "दमन", "દમણ"),
    d("Diu", "दीव", "દીવ"),
)

// Punjab: 23 districts, in Gurmukhi. Several are known by an older or shorter name (Mohali, Ropar,
// Nawanshahr, Muktsar), which the data uses as often as the official one.
private fun punjab() = listOf(
    d("Amritsar", "अमृतसर", "ਅੰਮ੍ਰਿਤਸਰ"),
    d("Barnala", "बरनाला", "ਬਰਨਾਲਾ"),
    d("Bhatinda", "बठिंडा", "ਬਠਿੰਡਾ", "Bathinda"),
    d("Faridkot", "फरीदकोट", "ਫ਼ਰੀਦਕੋਟ"),
    d("Fatehgarh", "फतेहगढ़ साहिब", "ਫ਼ਤਹਿਗੜ੍ਹ ਸਾਹਿਬ", "Fatehgarh Sahib"),
    d("Fazilka", "फाज़िल्का", "ਫ਼ਾਜ਼ਿਲਕਾ"),
    d("Ferozepur", "फ़िरोज़पुर", "ਫ਼ਿਰੋਜ਼ਪੁਰ", "Firozpur", "Firozepur"),
    d("Gurdaspur", "गुरदासपुर", "ਗੁਰਦਾਸਪੁਰ"),
    d("Hoshiarpur", "होशियारपुर", "ਹੁਸ਼ਿਆਰਪੁਰ"),
    d("Jalandhar", "जालंधर", "ਜਲੰਧਰ", "Jullundur"),
    d("Kapurthala", "कपूरथला", "ਕਪੂਰਥਲਾ"),
    d("Ludhiana", "लुधियाना", "ਲੁਧਿਆਣਾ"),
    d("Malerkotla", "मलेरकोटला", "ਮਾਲੇਰਕੋਟਲਾ"),
    d("Mansa", "मानसा", "ਮਾਨਸਾ"),
    d("Moga", "मोगा", "ਮੋਗਾ"),
    d("Mohali", "मोहाली", "ਮੋਹਾਲੀ", "SAS Nagar", "Sahibzada Ajit Singh Nagar"),
    d("Pathankot", "पठानकोट", "ਪਠਾਨਕੋਟ"),
    d("Patiala", "पटियाला", "ਪਟਿਆਲਾ"),
    d("Rupnagar", "रूपनगर", "ਰੂਪਨਗਰ", "Ropar"),
    d("Sangrur", "संगरूर", "ਸੰਗਰੂਰ"),
    d("Shaheed Bhagat Singh Nagar", "शहीद भगत सिंह नगर", "ਸ਼ਹੀਦ ਭਗਤ ਸਿੰਘ ਨਗਰ", "Nawanshahr", "SBS Nagar"),
    d("Sri Muktsar Sahib", "श्री मुक्तसर साहिब", "ਸ੍ਰੀ ਮੁਕਤਸਰ ਸਾਹਿਬ", "Muktsar"),
    d("Tarntaran", "तरनतारन", "ਤਰਨ ਤਾਰਨ"),
)

// West Bengal: 23 districts, in Bengali. The data writes the Medinipurs as "Medinipur(E)" and
// "Medinipur(W)"; the official Purba and Paschim names are aliases. The undivided Bardhaman was split in
// 2017, and a plain "Bardhaman" or "Burdwan" goes to Purba Bardhaman, which kept the town.
private fun westBengal() = listOf(
    d("Alipurduar", "अलीपुरद्वार", "আলিপুরদুয়ার"),
    d("Bankura", "बांकुड़ा", "বাঁকুড়া"),
    d("Birbhum", "बीरभूम", "বীরভূম"),
    d("Cooch Behar", "कूचबिहार", "কোচবিহার", "Koch Bihar", "Cooch Bihar"),
    d("Dakshin Dinajpur", "दक्षिण दिनाजपुर", "দক্ষিণ দিনাজপুর", "South Dinajpur"),
    d("Darjeeling", "दार्जिलिंग", "দার্জিলিং", "Darjiling"),
    d("Hooghly", "हुगली", "হুগলি", "Hugli"),
    d("Howrah", "हावड़ा", "হাওড়া", "Haora"),
    d("Jalpaiguri", "जलपाईगुड़ी", "জলপাইগুড়ি"),
    d("Jhargram", "झाड़ग्राम", "ঝাড়গ্রাম"),
    d("Kalimpong", "कालिम्पोंग", "কালিম্পং"),
    d("Kolkata", "कोलकाता", "কলকাতা", "Calcutta"),
    d("Malda", "मालदा", "মালদহ", "Maldah"),
    d("Medinipur(E)", "पूर्व मेदिनीपुर", "পূর্ব মেদিনীপুর", "Purba Medinipur", "East Medinipur", "East Midnapore"),
    d("Medinipur(W)", "पश्चिम मेदिनीपुर", "পশ্চিম মেদিনীপুর", "Paschim Medinipur", "West Medinipur", "West Midnapore"),
    d("Murshidabad", "मुर्शिदाबाद", "মুর্শিদাবাদ"),
    d("Nadia", "नदिया", "নদিয়া"),
    d("North 24 Parganas", "उत्तर 24 परगना", "উত্তর ২৪ পরগনা", "24 Parganas North", "North Twenty Four Parganas"),
    d("Paschim Bardhaman", "पश्चिम बर्धमान", "পশ্চিম বর্ধমান", "West Bardhaman", "West Burdwan"),
    d("Purba Bardhaman", "पूर्व बर्धमान", "পূর্ব বর্ধমান", "East Bardhaman", "East Burdwan", "Bardhaman", "Burdwan"),
    d("Purulia", "पुरुलिया", "পুরুলিয়া"),
    d("South 24 Parganas", "दक्षिण 24 परगना", "দক্ষিণ ২৪ পরগনা", "24 Parganas South", "South Twenty Four Parganas"),
    d("Uttar Dinajpur", "उत्तर दिनाजपुर", "উত্তর দিনাজপুর", "North Dinajpur"),
)

// Tripura: 8 districts, in Bengali, the language most of the state reads.
private fun tripura() = listOf(
    d("Dhalai", "धलाई", "ধলাই"),
    d("Gomati", "गोमती", "গোমতী"),
    d("Khowai", "खोवाई", "খোয়াই"),
    d("North Tripura", "उत्तर त्रिपुरा", "উত্তর ত্রিপুরা"),
    d("Sepahijala", "सिपाहीजला", "সিপাহীজলা", "Sipahijala"), // unsure: Hindi also writes सेपाहिजाला
    d("South Tripura", "दक्षिण त्रिपुरा", "দক্ষিণ ত্রিপুরা"),
    d("Unakoti", "उनाकोटी", "ঊনকোটি"),
    d("West Tripura", "पश्चिम त्रिपुरा", "পশ্চিম ত্রিপুরা"),
)
