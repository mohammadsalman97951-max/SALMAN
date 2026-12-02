package com.example.service

enum class OnlineCategory(val title: String, val hindiTitle: String, val description: String) {
    UP_LUCKNOW(
        title = "Uttar Pradesh & Lucknow",
        hindiTitle = "Uttar Pradesh & Lucknow Services",
        description = "e-District UP, Bhulekh, Electricity Bill, Police & Municipal portals"
    ),
    VEHICLE_SERVICES(
        title = "Vehicle & RTO",
        hindiTitle = "Vehicle, RC, Challan & Driving Licence",
        description = "Parivahan, Vahan, Sarathi, e-Challan & FASTag"
    ),
    GOVT_DOCUMENTS(
        title = "Govt Documents",
        hindiTitle = "Government Certificates & ID Cards",
        description = "Aadhaar, PAN, Voter ID, Ration Card, Passport & Ayushman Bharat"
    ),
    BANKING_HELP(
        title = "Banking Help",
        hindiTitle = "Banking Help & SMS Guide",
        description = "IFSC, passbook, debit/credit entries & safe online banking"
    ),
    OTHER_WORK(
        title = "Other Online Work",
        hindiTitle = "Other Online Services",
        description = "Job forms, resumes, email, train/bus info & PDF tools"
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
            hindiTitle = "e-District UP (Caste, Income, Domicile, Birth/Death)",
            officialUrl = "https://edistrict.up.gov.in",
            domainBadge = "edistrict.up.gov.in",
            summaryHindi = "Official portal for Income, Caste, Domicile, Birth, and Death certificates in UP. Apply via Citizen Login (e-Sathi) or CSC."
        ),
        OfficialPortalItem(
            id = "up_bhulekh",
            category = OnlineCategory.UP_LUCKNOW,
            title = "UP Bhulekh (Land Records)",
            hindiTitle = "UP Bhulekh (Khatauni & Land Records)",
            officialUrl = "https://upbhulekh.gov.in",
            domainBadge = "upbhulekh.gov.in",
            summaryHindi = "Check UP Khatauni copies, Gata numbers, and land ownership records online."
        ),
        OfficialPortalItem(
            id = "up_uppcl",
            category = OnlineCategory.UP_LUCKNOW,
            title = "UPPCL Electricity Bill",
            hindiTitle = "UP Electricity Bill (Urban/Rural & Lucknow)",
            officialUrl = "https://www.uppclonline.com",
            domainBadge = "uppclonline.com",
            summaryHindi = "Check your UP electricity bill, download receipts, and pay securely on the official UPPCL portal."
        ),
        OfficialPortalItem(
            id = "up_police",
            category = OnlineCategory.UP_LUCKNOW,
            title = "UP Police Citizen Services",
            hindiTitle = "UP Police (e-FIR, Character Verification)",
            officialUrl = "https://uppolice.gov.in",
            domainBadge = "uppolice.gov.in",
            summaryHindi = "Official UP Police website for Character Certificate, tenant verification, and UPCOP citizen services."
        ),
        OfficialPortalItem(
            id = "lucknow_lmc",
            category = OnlineCategory.UP_LUCKNOW,
            title = "Lucknow Municipal Corporation",
            hindiTitle = "Lucknow Municipal Corp (House & Water Tax)",
            officialUrl = "https://lmc.up.nic.in",
            domainBadge = "lmc.up.nic.in",
            summaryHindi = "Official Lucknow Municipal Corporation portal for property tax, civic services, and local notices."
        ),

        // Vehicle & RTO Services
        OfficialPortalItem(
            id = "parivahan_main",
            category = OnlineCategory.VEHICLE_SERVICES,
            title = "Parivahan Sewa (MoRTH)",
            hindiTitle = "Parivahan Sewa (RC, Fitness, PUC & Vehicle Services)",
            officialUrl = "https://parivahan.gov.in",
            domainBadge = "parivahan.gov.in",
            summaryHindi = "Official Government of India transport portal for RC status, vehicle details, hypothecation, PUC, and RTO services."
        ),
        OfficialPortalItem(
            id = "sarathi_dl",
            category = OnlineCategory.VEHICLE_SERVICES,
            title = "Sarathi Driving Licence",
            hindiTitle = "Sarathi Portal (Learner & Driving Licence)",
            officialUrl = "https://sarathi.parivahan.gov.in",
            domainBadge = "sarathi.parivahan.gov.in",
            summaryHindi = "Apply for a new Learner Licence (LL), Driving Licence (DL) renewal, and slot booking (select UP RTO)."
        ),
        OfficialPortalItem(
            id = "echallan",
            category = OnlineCategory.VEHICLE_SERVICES,
            title = "e-Challan Traffic Check",
            hindiTitle = "e-Challan Status Check & Payment",
            officialUrl = "https://echallan.parivahan.gov.in",
            domainBadge = "echallan.parivahan.gov.in",
            summaryHindi = "Check pending traffic challans using your vehicle registration number or challan number."
        ),
        OfficialPortalItem(
            id = "fastag_npci",
            category = OnlineCategory.VEHICLE_SERVICES,
            title = "NETC FASTag Portal",
            hindiTitle = "FASTag Information & Recharge Guide",
            officialUrl = "https://www.npci.org.in/what-we-do/netc-fastag/product-overview",
            domainBadge = "npci.org.in",
            summaryHindi = "Official NPCI NETC FASTag information, toll transaction rules, and bank support guidance."
        ),

        // Government Documents
        OfficialPortalItem(
            id = "uidai_aadhaar",
            category = OnlineCategory.GOVT_DOCUMENTS,
            title = "UIDAI MyAadhaar",
            hindiTitle = "Aadhaar Card Services (UIDAI)",
            officialUrl = "https://myaadhaar.uidai.gov.in",
            domainBadge = "myaadhaar.uidai.gov.in",
            summaryHindi = "Download Aadhaar, update address, and order PVC Aadhaar card (requires your own Aadhaar OTP)."
        ),
        OfficialPortalItem(
            id = "pan_incometax",
            category = OnlineCategory.GOVT_DOCUMENTS,
            title = "Income Tax & PAN Services",
            hindiTitle = "PAN Card & Aadhaar-PAN Linking",
            officialUrl = "https://www.incometax.gov.in",
            domainBadge = "incometax.gov.in",
            summaryHindi = "Official portal for e-Filing, PAN-Aadhaar linking status, and Instant e-PAN."
        ),
        OfficialPortalItem(
            id = "voter_eci",
            category = OnlineCategory.GOVT_DOCUMENTS,
            title = "Voter Service Portal (ECI)",
            hindiTitle = "Voter ID Card (ECI Portal)",
            officialUrl = "https://voters.eci.gov.in",
            domainBadge = "voters.eci.gov.in",
            summaryHindi = "Election Commission portal for new Voter ID application (Form 6), corrections, and e-EPIC download."
        ),
        OfficialPortalItem(
            id = "ration_nfsa",
            category = OnlineCategory.GOVT_DOCUMENTS,
            title = "UP / NFSA Ration Card",
            hindiTitle = "Ration Card Portal (FCS UP / NFSA)",
            officialUrl = "https://fcs.up.gov.in",
            domainBadge = "fcs.up.gov.in",
            summaryHindi = "Uttar Pradesh Food & Civil Supplies department — check ration card lists, eligibility, and application status."
        ),
        OfficialPortalItem(
            id = "passport_seva",
            category = OnlineCategory.GOVT_DOCUMENTS,
            title = "Passport Seva",
            hindiTitle = "Passport Seva (Ministry of External Affairs)",
            officialUrl = "https://www.passportindia.gov.in",
            domainBadge = "passportindia.gov.in",
            summaryHindi = "Official website for fresh passport applications, renewals, and Lucknow PSK appointments."
        ),
        OfficialPortalItem(
            id = "ayushman_pmjay",
            category = OnlineCategory.GOVT_DOCUMENTS,
            title = "Ayushman Bharat (PM-JAY)",
            hindiTitle = "Ayushman Bharat Card (PM-JAY)",
            officialUrl = "https://beneficiary.nha.gov.in",
            domainBadge = "beneficiary.nha.gov.in",
            summaryHindi = "Check Ayushman card eligibility and download your card via e-KYC."
        ),

        // Banking Help (Official informational portals)
        OfficialPortalItem(
            id = "rbi_kehta_hai",
            category = OnlineCategory.BANKING_HELP,
            title = "RBI Safe Banking Guide",
            hindiTitle = "RBI Safe Banking & Fraud Prevention",
            officialUrl = "https://www.rbi.org.in",
            domainBadge = "rbi.org.in",
            summaryHindi = "Official RBI guidelines for IFSC, passbooks, NEFT/IMPS/UPI rules, and avoiding cyber fraud. Yesmin never asks for OTP, PIN, or CVV.",
            requiresUserOtpOrFee = false
        ),
        OfficialPortalItem(
            id = "npci_upi",
            category = OnlineCategory.BANKING_HELP,
            title = "NPCI UPI Help & Dispute",
            hindiTitle = "NPCI UPI Help & Complaint Process",
            officialUrl = "https://www.npci.org.in",
            domainBadge = "npci.org.in",
            summaryHindi = "Understand pending UPI payments, bank statement entries, and official dispute redressal.",
            requiresUserOtpOrFee = false
        ),

        // Other Online Work
        OfficialPortalItem(
            id = "irctc_rail",
            category = OnlineCategory.OTHER_WORK,
            title = "IRCTC Train Ticket & PNR",
            hindiTitle = "Train Ticket Booking & PNR Guide",
            officialUrl = "https://www.irctc.co.in",
            domainBadge = "irctc.co.in",
            summaryHindi = "Official railway ticket booking portal. Always enter your own login and payment details directly."
        ),
        OfficialPortalItem(
            id = "upsrtc_bus",
            category = OnlineCategory.OTHER_WORK,
            title = "UPSRTC Bus Booking (UP)",
            hindiTitle = "UP Roadways Bus Booking",
            officialUrl = "https://upsrtc.up.gov.in",
            domainBadge = "upsrtc.up.gov.in",
            summaryHindi = "Official Uttar Pradesh State Roadways bus schedules and online ticket booking for Lucknow and nearby cities."
        )
    )
}
