package com.example.womensafetyapp.util

data class SafetyTip(
    val id: Int,
    val category: String,
    val title: String,
    val summary: String,
    val actionSteps: List<String>
)

data class HelplineInfo(
    val id: Int,
    val name: String,
    val number: String,
    val description: String,
    val availability: String
)

object SafetyContentProvider {

    val tipCategories = listOf(
        "All",
        "Travel Safety",
        "Night Commute",
        "Self-Defense",
        "Digital Privacy",
        "Workplace & Campus"
    )

    val safetyTips = listOf(
        SafetyTip(
            id = 1,
            category = "Travel Safety",
            title = "Verify Cab & Ride-Share Details Before Boarding",
            summary = "Always cross-check driver name, vehicle registration plate, and share your live trip status.",
            actionSteps = listOf(
                "Match the license plate and driver photo with the app before opening the door.",
                "Sit in the back seat behind the driver or on the passenger side near the door.",
                "Share your live GPS link with at least one trusted contact before starting the ride."
            )
        ),
        SafetyTip(
            id = 2,
            category = "Night Commute",
            title = "Stick to Well-Lit, Populated Routes",
            summary = "Avoid isolated shortcuts at night and keep your emergency SOS ready for one-tap activation.",
            actionSteps = listOf(
                "Enable Shake-to-Alert in your Safety Dashboard before walking alone at night.",
                "Keep one ear free when wearing earphones so you stay aware of footsteps and traffic.",
                "Walk confidently facing oncoming traffic when possible and stay near open shops."
            )
        ),
        SafetyTip(
            id = 3,
            category = "Self-Defense",
            title = "Use Your Voice and Target Vulnerable Areas",
            summary = "Create distance fast and attract attention using loud, firm commands if confronted.",
            actionSteps = listOf(
                "Shout specific phrases like 'Call the police!' or 'Fire!' to draw immediate bystander help.",
                "If grabbed, strike vulnerable targets such as eyes, nose, throat, or shins and run toward light.",
                "Use everyday items like keys, a sturdy umbrella, or a high-lumen flashlight to create a distraction."
            )
        ),
        SafetyTip(
            id = 4,
            category = "Self-Defense",
            title = "Use the Fake Call Escape Strategy",
            summary = "Exit uncomfortable social or commute situations smoothly using a scheduled fake phone call.",
            actionSteps = listOf(
                "Trigger a 5s or 15s Fake Call from the Home Dashboard if someone is making you uneasy.",
                "Answer aloud and mention meeting someone nearby ('I see you by the main gate, coming now!').",
                "Move immediately toward a crowded area, security desk, or public store."
            )
        ),
        SafetyTip(
            id = 5,
            category = "Digital Privacy",
            title = "Lock Down Location & Personal Metadata",
            summary = "Prevent unwanted tracking by auditing social media sharing and app permissions regularly.",
            actionSteps = listOf(
                "Wait until after you leave a venue before posting photos or location check-ins online.",
                "Disable 'Show exact location' in social apps unless sharing privately with trusted family.",
                "Keep your lock screen PIN/biometrics enabled so emergency contacts remain protected."
            )
        ),
        SafetyTip(
            id = 6,
            category = "Workplace & Campus",
            title = "Know Campus Escort & Security Protocols",
            summary = "Save local security desk numbers and use buddy systems during late shifts or library hours.",
            actionSteps = listOf(
                "Add a local security desk or roommate as a selected Trusted Contact in the Contacts tab.",
                "Check building exits and security booths whenever visiting a new workplace or campus.",
                "Keep your phone charged above 20% or carry a compact power bank when commuting late."
            )
        ),
        SafetyTip(
            id = 7,
            category = "Night Commute",
            title = "Hotel & Apartment Door Security Check",
            summary = "Inspect locks, peepholes, and never confirm you are alone to unfamiliar visitors or callers.",
            actionSteps = listOf(
                "Engage deadbolts and door chains immediately upon entering your home or hotel room.",
                "Verify food or package deliveries through the intercom before opening the door.",
                "Keep emergency shoes, phone, and keys beside your bed within easy reach."
            )
        )
    )

    val helplines = listOf(
        HelplineInfo(
            id = 1,
            name = "National Emergency Number",
            number = "112",
            description = "Unified emergency response for police, fire, and medical assistance.",
            availability = "24/7 Toll-Free"
        ),
        HelplineInfo(
            id = 2,
            name = "Women Helpline",
            number = "1091",
            description = "Dedicated helpline for women in distress and immediate police dispatch.",
            availability = "24/7 Toll-Free"
        ),
        HelplineInfo(
            id = 3,
            name = "Domestic Abuse Helpline",
            number = "181",
            description = "Support, counseling, and emergency rescue for women facing violence.",
            availability = "24/7 Toll-Free"
        ),
        HelplineInfo(
            id = 4,
            name = "Police Control Room",
            number = "100",
            description = "Direct emergency police assistance and patrol response.",
            availability = "24/7 Toll-Free"
        ),
        HelplineInfo(
            id = 5,
            name = "Medical Ambulance",
            number = "108",
            description = "Emergency ambulance and paramedic medical transport.",
            availability = "24/7 Toll-Free"
        ),
        HelplineInfo(
            id = 6,
            name = "Cyber Crime Helpline",
            number = "1930",
            description = "Report online harassment, stalking, blackmail, or financial fraud.",
            availability = "24/7 Support"
        ),
        HelplineInfo(
            id = 7,
            name = "Childline Emergency",
            number = "1098",
            description = "Emergency assistance for minors and young girls in danger.",
            availability = "24/7 Toll-Free"
        )
    )
}
