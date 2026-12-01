package com.example.service

enum class OnlineCategory(val title: String, val hindiTitle: String, val description: String) {
    UP_LUCKNOW(
        title = "Uttar Pradesh & Lucknow",
        hindiTitle = "उत्तर प्रदेश व लखनऊ सेवाएं",
        description = "e-District UP, भूलेख, बिजली बिल, पुलिस और नगर निगम पोर्टल"
    ),
    VEHICLE_SERVICES(
        title = "Vehicle & RTO",
        hindiTitle = "वाहन, RC, चालान व ड्राइविंग लाइसेंस",
        description = "Parivahan, Vahan, Sarathi, e-Challan और FASTag"
    ),
    GOVT_DOCUMENTS(
        title = "Govt Documents",
        hindiTitle = "सरकारी प्रमाण-पत्र व पहचान पत्र",
        description = "आधार, पैन, वोटर ID, राशन कार्ड, पासपोर्ट व आयुष्मान भारत"
    ),
    BANKING_HELP(
        title = "Banking Help",
        hindiTitle = "बैंकिंग सहायता व SMS समझें",
        description = "IFSC, पासबुक, डेबिट/क्रेडिट एंट्री व सुरक्षित ऑनलाइन बैंकिंग"
    ),
    OTHER_WORK(
        title = "Other Online Work",
        hindiTitle = "अन्य ऑनलाइन काम",
        description = "जॉब फॉर्म, रिज़्यूमे, ईमेल, ट्रेन/बस जानकारी व PDF टूल्स"
    )
}

data class OfficialPortalItem(
    val id: String,
    val category: OnlineCategory,
    val title: String,
    val hindiTitle: String,
    val officialUrl: String,
    val domainBadge: String,
    val summaryHindi: String,
    val requiresUserOtpOrFee: Boolean = true
)

object OnlineServicesModule {

    val portals: List<OfficialPortalItem> = listOf(
        // Uttar Pradesh & Lucknow Priority
        OfficialPortalItem(
            id = "up_edistrict",
            category = OnlineCategory.UP_LUCKNOW,
            title = "e-District Uttar Pradesh",
            hindiTitle = "ई-डिस्ट्रिक्ट यूपी (जाति, आय, निवास, जन्म/मृत्यु)",
            officialUrl = "https://edistrict.up.gov.in",
            domainBadge = "edistrict.up.gov.in",
            summaryHindi = "UP में आय, जाति, निवास (Domicile), जन्म और मृत्यु प्रमाण-पत्र के लिए आधिकारिक पोर्टल। Citizen Login (e-Sathi) या जनसेवा केंद्र से आवेदन करें।"
        ),
        OfficialPortalItem(
            id = "up_bhulekh",
            category = OnlineCategory.UP_LUCKNOW,
            title = "UP Bhulekh (Land Records)",
            hindiTitle = "यूपी भूलेख (खतौनी व ज़मीन रिकॉर्ड)",
            officialUrl = "https://upbhulekh.gov.in",
            domainBadge = "upbhulekh.gov.in",
            summaryHindi = "उत्तर प्रदेश की खतौनी की नकल, गाटा संख्या और भूमि रिकॉर्ड ऑनलाइन देखें।"
        ),
        OfficialPortalItem(
            id = "up_uppcl",
            category = OnlineCategory.UP_LUCKNOW,
            title = "UPPCL Electricity Bill",
            hindiTitle = "यूपी बिजली बिल (शहरी/ग्रामीण व लखनऊ)",
            officialUrl = "https://www.uppclonline.com",
            domainBadge = "uppclonline.com",
            summaryHindi = "UP बिजली बिल चेक करें, रसीद डाउनलोड करें और आधिकारिक पेमेंट पोर्टल से भुगतान करें।"
        ),
        OfficialPortalItem(
            id = "up_police",
            category = OnlineCategory.UP_LUCKNOW,
            title = "UP Police Citizen Services",
            hindiTitle = "यूपी पुलिस (e-FIR, चरित्र सत्यापन)",
            officialUrl = "https://uppolice.gov.in",
            domainBadge = "uppolice.gov.in",
            summaryHindi = "यूपी पुलिस की आधिकारिक वेबसाइट — Character Certificate, किरायेदार सत्यापन और UPCOP सेवाएं।"
        ),
        OfficialPortalItem(
            id = "lucknow_lmc",
            category = OnlineCategory.UP_LUCKNOW,
            title = "Lucknow Municipal Corporation",
            hindiTitle = "लखनऊ नगर निगम (हाउस टैक्स व जल कर)",
            officialUrl = "https://lmc.up.nic.in",
            domainBadge = "lmc.up.nic.in",
            summaryHindi = "लखनऊ नगर निगम की आधिकारिक सेवाओं, प्रॉपर्टी टैक्स और स्थानीय सूचनाओं के लिए पोर्टल।"
        ),

        // Vehicle & RTO Services
        OfficialPortalItem(
            id = "parivahan_main",
            category = OnlineCategory.VEHICLE_SERVICES,
            title = "Parivahan Sewa (MoRTH)",
            hindiTitle = "परिवहन सेवा (RC, फिटनेस, PUC व वाहन सेवाएं)",
            officialUrl = "https://parivahan.gov.in",
            domainBadge = "parivahan.gov.in",
            summaryHindi = "भारत सरकार का आधिकारिक परिवहन पोर्टल — RC स्टेटस, गाड़ी विवरण, हाइपोथेकेशन, PUC और RTO सेवाएं।"
        ),
        OfficialPortalItem(
            id = "sarathi_dl",
            category = OnlineCategory.VEHICLE_SERVICES,
            title = "Sarathi Driving Licence",
            hindiTitle = "सारथी पोर्टल (लर्नर व ड्राइविंग लाइसेंस)",
            officialUrl = "https://sarathi.parivahan.gov.in",
            domainBadge = "sarathi.parivahan.gov.in",
            summaryHindi = "नया लर्नर लाइसेंस (LL), ड्राइविंग लाइसेंस (DL) रिन्यूअल और स्लॉट बुकिंग (UP RTO चुनें)।"
        ),
        OfficialPortalItem(
            id = "echallan",
            category = OnlineCategory.VEHICLE_SERVICES,
            title = "e-Challan Traffic Check",
            hindiTitle = "ई-चालान चेक व भुगतान",
            officialUrl = "https://echallan.parivahan.gov.in",
            domainBadge = "echallan.parivahan.gov.in",
            summaryHindi = "गाड़ी नंबर या चालान नंबर से पेंडिंग ट्रैफिक चालान की जांच करें।"
        ),
        OfficialPortalItem(
            id = "fastag_npci",
            category = OnlineCategory.VEHICLE_SERVICES,
            title = "NETC FASTag Portal",
            hindiTitle = "FASTag जानकारी व रिचार्ज गाइड",
            officialUrl = "https://www.npci.org.in/what-we-do/netc-fastag/product-overview",
            domainBadge = "npci.org.in",
            summaryHindi = "NPCI NETC FASTag की आधिकारिक जानकारी, टोल लेन-देन नियम और बैंक ग्राहक सेवा मार्गदर्शन।"
        ),

        // Government Documents
        OfficialPortalItem(
            id = "uidai_aadhaar",
            category = OnlineCategory.GOVT_DOCUMENTS,
            title = "UIDAI MyAadhaar",
            hindiTitle = "आधार कार्ड सेवाएं (UIDAI)",
            officialUrl = "https://myaadhaar.uidai.gov.in",
            domainBadge = "myaadhaar.uidai.gov.in",
            summaryHindi = "आधार डाउनलोड, पता अपडेट और PVC कार्ड ऑर्डर (आधार OTP स्वयं दर्ज करना आवश्यक है)।"
        ),
        OfficialPortalItem(
            id = "pan_incometax",
            category = OnlineCategory.GOVT_DOCUMENTS,
            title = "Income Tax & PAN Services",
            hindiTitle = "पैन कार्ड व आधार-पैन लिंक",
            officialUrl = "https://www.incometax.gov.in",
            domainBadge = "incometax.gov.in",
            summaryHindi = "ई-फाइलिंग, पैन-आधार लिंकिंग स्टेटस और Instant e-PAN की आधिकारिक वेबसाइट।"
        ),
        OfficialPortalItem(
            id = "voter_eci",
            category = OnlineCategory.GOVT_DOCUMENTS,
            title = "Voter Service Portal (ECI)",
            hindiTitle = "वोटर ID कार्ड (ECI पोर्टल)",
            officialUrl = "https://voters.eci.gov.in",
            domainBadge = "voters.eci.gov.in",
            summaryHindi = "नया वोटर ID आवेदन (Form 6), सुधार और e-EPIC डाउनलोड के लिए निर्वाचन आयोग पोर्टल।"
        ),
        OfficialPortalItem(
            id = "ration_nfsa",
            category = OnlineCategory.GOVT_DOCUMENTS,
            title = "UP / NFSA Ration Card",
            hindiTitle = "राशन कार्ड पोर्टल (FCS UP / NFSA)",
            officialUrl = "https://fcs.up.gov.in",
            domainBadge = "fcs.up.gov.in",
            summaryHindi = "उत्तर प्रदेश खाद्य एवं रसद विभाग — राशन कार्ड सूची, पात्रता और आवेदन स्थिति देखें।"
        ),
        OfficialPortalItem(
            id = "passport_seva",
            category = OnlineCategory.GOVT_DOCUMENTS,
            title = "Passport Seva",
            hindiTitle = "पासपोर्ट सेवा (विदेश मंत्रालय)",
            officialUrl = "https://www.passportindia.gov.in",
            domainBadge = "passportindia.gov.in",
            summaryHindi = "नए पासपोर्ट आवेदन, रिन्यूअल और लखनऊ PSK अपॉइंटमेंट के लिए आधिकारिक वेबसाइट।"
        ),
        OfficialPortalItem(
            id = "ayushman_pmjay",
            category = OnlineCategory.GOVT_DOCUMENTS,
            title = "Ayushman Bharat (PM-JAY)",
            hindiTitle = "आयुष्मान भारत कार्ड (PM-JAY)",
            officialUrl = "https://beneficiary.nha.gov.in",
            domainBadge = "beneficiary.nha.gov.in",
            summaryHindi = "आयुष्मान कार्ड पात्रता जांचें और e-KYC के ज़रिए कार्ड डाउनलोड करें।"
        ),

        // Banking Help (Official informational portals)
        OfficialPortalItem(
            id = "rbi_kehta_hai",
            category = OnlineCategory.BANKING_HELP,
            title = "RBI Safe Banking Guide",
            hindiTitle = "RBI सुरक्षित बैंकिंग व धोखाधड़ी बचाव",
            officialUrl = "https://www.rbi.org.in",
            domainBadge = "rbi.org.in",
            summaryHindi = "IFSC, पासबुक, NEFT/IMPS/UPI नियम और साइबर फ्रॉड से बचने के आधिकारिक RBI दिशा-निर्देश। Yesmin कभी OTP, PIN या CVV नहीं मांगती।",
            requiresUserOtpOrFee = false
        ),
        OfficialPortalItem(
            id = "npci_upi",
            category = OnlineCategory.BANKING_HELP,
            title = "NPCI UPI Help & Dispute",
            hindiTitle = "NPCI UPI सहायता व शिकायत",
            officialUrl = "https://www.npci.org.in",
            domainBadge = "npci.org.in",
            summaryHindi = "अटके हुए UPI पेमेंट, बैंक स्टेटमेंट एंट्री और आधिकारिक शिकायत प्रक्रिया समझें।",
            requiresUserOtpOrFee = false
        ),

        // Other Online Work
        OfficialPortalItem(
            id = "irctc_rail",
            category = OnlineCategory.OTHER_WORK,
            title = "IRCTC Train Ticket & PNR",
            hindiTitle = "ट्रेन टिकट बुकिंग व PNR गाइड",
            officialUrl = "https://www.irctc.co.in",
            domainBadge = "irctc.co.in",
            summaryHindi = "आधिकारिक रेल टिकट बुकिंग पोर्टल। टिकट बुक करते समय लॉगिन व पेमेंट स्वयं करें।"
        ),
        OfficialPortalItem(
            id = "upsrtc_bus",
            category = OnlineCategory.OTHER_WORK,
            title = "UPSRTC Bus Booking (UP)",
            hindiTitle = "यूपी रोडवेज़ बस बुकिंग",
            officialUrl = "https://upsrtc.up.gov.in",
            domainBadge = "upsrtc.up.gov.in",
            summaryHindi = "लखनऊ व उत्तर प्रदेश के विभिन्न शहरों के लिए सरकारी रोडवेज़ बस समय और ऑनलाइन बुकिंग।"
        )
    )
}
