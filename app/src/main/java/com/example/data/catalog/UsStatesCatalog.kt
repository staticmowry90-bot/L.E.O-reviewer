package com.example.data.catalog

import android.net.Uri

data class UsStateInfo(
    val code: String,
    val name: String,
    val primaryCity: String,
    val majorCities: List<String>,
    val gridRow: Int,
    val gridCol: Int,
    val latitude: Double,
    val longitude: Double,
    val zipMin: Int,
    val zipMax: Int,
    val postAgencyName: String,
    val postPortalUrl: String,
    val courtPortalName: String,
    val courtPortalUrl: String,
    val publicRecordsLaw: String,
    val neighborStates: List<String>,
) {
    fun muckRockSearchUrl(query: String = "", city: String? = null): String {
        val parts = listOfNotNull(name, city?.takeIf { it.isNotBlank() }, query.takeIf { it.isNotBlank() } ?: "police misconduct")
            .joinToString(" ")
        return "https://www.muckrock.com/foi/list/?q=${Uri.encode(parts)}"
    }

    fun courtListenerSearchUrl(keyword: String = "police excessive force", city: String? = null): String {
        val parts = listOfNotNull("\"$keyword\"", name, city?.takeIf { it.isNotBlank() })
            .joinToString(" ")
        return "https://www.courtlistener.com/?q=${Uri.encode(parts)}&type=r"
    }

    fun investigativeNewsSearchUrl(keyword: String = "police misconduct", city: String? = null): String {
        val parts = listOfNotNull(name, city?.takeIf { it.isNotBlank() }, keyword, "FOIA OR misconduct OR settlement")
            .joinToString(" ")
        return "https://news.google.com/search?q=${Uri.encode(parts)}"
    }

    fun bangorDailyNewsSearchUrl(keyword: String = "police misconduct"): String =
        "https://www.bangordailynews.com/?s=${Uri.encode(keyword)}"

    fun pressHeraldSearchUrl(keyword: String = "police misconduct"): String =
        "https://www.pressherald.com/?s=${Uri.encode(keyword)}"

    fun redditSearchUrl(keyword: String = "police misconduct", city: String? = null): String {
        val parts = listOfNotNull(name, city?.takeIf { it.isNotBlank() }, keyword)
            .joinToString(" ")
        return "https://www.reddit.com/search/?q=${Uri.encode(parts)}"
    }

    fun youtubeAuditSearchUrl(keyword: String = "police bodycam", city: String? = null): String {
        val parts = listOfNotNull(name, city?.takeIf { it.isNotBlank() }, "$keyword OR audit")
            .joinToString(" ")
        return "https://www.youtube.com/results?search_query=${Uri.encode(parts)}"
    }

    fun bradyListSearchUrl(query: String = ""): String {
        val q = if (query.isNotBlank()) "$query $name" else name
        return "https://giglio-bradylist.com/search?q=${Uri.encode(q)}"
    }

    fun openOversightSearchUrl(): String =
        "https://openoversight.com/"

    fun ndiSearchUrl(): String =
        "https://www.usatoday.com/in-depth/news/investigations/2019/04/24/usa-today-revealing-misconduct-records-police-cops/3223984002/"
}

object UsStatesCatalog {
    // 11 columns (0..10) x 8 rows (0..7) classic U.S. geographic tile cartogram layout
    val allStates: List<UsStateInfo> = listOf(
        UsStateInfo(
            "AK", "Alaska", "Anchorage", listOf("Anchorage", "Fairbanks", "Juneau"),
            0, 0, 61.2181, -149.9003, 99500, 99999,
            "Alaska Police Standards Council (APSC)", "https://dps.alaska.gov/APSC/Home",
            "Alaska CourtView Public Records", "https://records.courts.alaska.gov",
            "Alaska Public Records Act (AS 40.25)", listOf("WA", "OR", "HI"),
        ),
        UsStateInfo(
            "ME", "Maine", "Portland", listOf("Portland", "Bangor", "Lewiston"),
            0, 10, 43.6591, -70.2568, 3900, 4999,
            "Maine Criminal Justice Academy Board", "https://www.maine.gov/dps/mcja",
            "Maine Judicial Branch Public Portal", "https://www.courts.maine.gov",
            "Maine Freedom of Access Act (FOAA)", listOf("NH", "VT", "MA"),
        ),

        UsStateInfo(
            "WI", "Wisconsin", "Milwaukee", listOf("Milwaukee", "Madison", "Green Bay"),
            1, 5, 43.0389, -87.9065, 53000, 54999,
            "Wisconsin Law Enforcement Standards Board", "https://wilenet.widoj.gov",
            "Wisconsin Circuit Court Access (WCCA)", "https://wcca.wicourts.gov",
            "Wisconsin Open Records Law", listOf("MN", "IA", "IL", "MI"),
        ),
        UsStateInfo(
            "VT", "Vermont", "Burlington", listOf("Burlington", "Montpelier"),
            1, 9, 44.4759, -73.2121, 5000, 5999,
            "Vermont Criminal Justice Council", "https://vcjc.vermont.gov",
            "Vermont Judiciary Public Portal", "https://publicportal.courts.vt.gov",
            "Vermont Public Records Act", listOf("NY", "NH", "MA"),
        ),
        UsStateInfo(
            "NH", "New Hampshire", "Manchester", listOf("Manchester", "Concord", "Nashua"),
            1, 10, 42.9956, -71.4548, 3000, 3899,
            "NH Police Standards & Training Council", "https://www.pstc.nh.gov",
            "NH Judicial Branch Case Access", "https://www.courts.nh.gov",
            "NH Right-to-Know Law (RSA 91-A)", listOf("ME", "VT", "MA"),
        ),

        UsStateInfo(
            "WA", "Washington", "Seattle", listOf("Seattle", "Tacoma", "Spokane"),
            2, 0, 47.6062, -122.3321, 98000, 99499,
            "Washington CJTC Certification Portal", "https://cjtc.wa.gov",
            "Washington Courts Case Search", "https://dw.courts.wa.gov",
            "Washington Public Records Act (RCW 42.56)", listOf("OR", "ID", "AK"),
        ),
        UsStateInfo(
            "ID", "Idaho", "Boise", listOf("Boise", "Meridian", "Idaho Falls"),
            2, 1, 43.6150, -116.2023, 83200, 83899,
            "Idaho POST Decertification Index", "https://post.idaho.gov",
            "Idaho iCourt Public Portal", "https://mycourts.idaho.gov",
            "Idaho Public Records Act", listOf("WA", "OR", "NV", "UT", "WY", "MT"),
        ),
        UsStateInfo(
            "MT", "Montana", "Billings", listOf("Billings", "Missoula", "Helena"),
            2, 2, 45.7833, -108.5007, 59000, 59999,
            "Montana Public Safety Officer Standards (POST)", "https://dojmt.gov/post",
            "Montana Judicial Branch Court Search", "https://courts.mt.gov",
            "Montana Constitution Art. II § 9 (Right to Know)", listOf("ID", "WY", "ND", "SD"),
        ),
        UsStateInfo(
            "ND", "North Dakota", "Fargo", listOf("Fargo", "Bismarck", "Grand Forks"),
            2, 3, 46.8772, -96.7898, 58000, 58899,
            "ND Peace Officer Standards & Training Board", "https://www.post.nd.gov",
            "North Dakota Courts Records Inquiry", "https://publicsearch.ndcourts.gov",
            "North Dakota Open Records Statute", listOf("MT", "SD", "MN"),
        ),
        UsStateInfo(
            "MN", "Minnesota", "Minneapolis", listOf("Minneapolis", "St. Paul", "Duluth"),
            2, 4, 44.9778, -93.2650, 55000, 56799,
            "Minnesota POST Board Public Lookup", "https://dps.mn.gov/entity/post",
            "Minnesota Court Records Online (MCRO)", "https://publicaccess.courts.state.mn.us",
            "Minnesota Government Data Practices Act", listOf("ND", "SD", "IA", "WI"),
        ),
        UsStateInfo(
            "IL", "Illinois", "Chicago", listOf("Chicago", "Aurora", "Springfield"),
            2, 5, 41.8781, -87.6298, 60000, 62999,
            "Illinois Law Enforcement Training & Standards (ILETSB)", "https://www.ptb.illinois.gov",
            "Illinois Courts / Cook County Case Search", "https://www.illinoiscourts.gov",
            "Illinois Freedom of Information Act (5 ILCS 140)", listOf("WI", "IA", "MO", "KY", "IN"),
        ),
        UsStateInfo(
            "MI", "Michigan", "Detroit", listOf("Detroit", "Grand Rapids", "Ann Arbor"),
            2, 6, 42.3314, -83.0458, 48000, 49999,
            "Michigan Commission on Law Enforcement (MCOLES)", "https://www.michigan.gov/mcoles",
            "Michigan MiCOURT Case Search", "https://micourt.courts.michigan.gov",
            "Michigan Freedom of Information Act", listOf("WI", "IN", "OH"),
        ),
        UsStateInfo(
            "NY", "New York", "New York", listOf("New York", "Buffalo", "Rochester", "Albany"),
            2, 8, 40.7128, -74.0060, 10000, 14999,
            "NY DCJS Police Officer Decertification Registry", "https://www.criminaljustice.ny.gov",
            "NY State Unified Court System WebCivil/WebCrims", "https://iapps.courts.state.ny.us",
            "NY FOIL & Repeal of Civil Rights Law § 50-a", listOf("NJ", "PA", "CT", "MA", "VT"),
        ),
        UsStateInfo(
            "MA", "Massachusetts", "Boston", listOf("Boston", "Worcester", "Cambridge"),
            2, 9, 42.3601, -71.0589, 1000, 2799,
            "Massachusetts POST Commission Public Database", "https://www.mass.gov/orgs/peace-officer-standards-and-training-commission",
            "Massachusetts Trial Court MassCourts", "https://www.masscourts.org",
            "Massachusetts Public Records Law", listOf("NY", "VT", "NH", "RI", "CT"),
        ),
        UsStateInfo(
            "RI", "Rhode Island", "Providence", listOf("Providence", "Warwick", "Cranston"),
            2, 10, 41.8240, -71.4128, 2800, 2999,
            "Rhode Island POST Commission", "https://rimpa.ri.gov",
            "Rhode Island Judiciary Public Portal", "https://publicportal.courts.ri.gov",
            "Rhode Island Access to Public Records Act (APRA)", listOf("MA", "CT"),
        ),

        UsStateInfo(
            "OR", "Oregon", "Portland", listOf("Portland", "Eugene", "Salem"),
            3, 0, 45.5152, -122.6784, 97000, 97999,
            "Oregon DPSST Officer Discipline & Revocation", "https://www.oregon.gov/dpsst",
            "Oregon Judicial Department Online Records", "https://webportal.courts.oregon.gov",
            "Oregon Public Records Law (ORS 192)", listOf("WA", "ID", "NV", "CA"),
        ),
        UsStateInfo(
            "NV", "Nevada", "Las Vegas", listOf("Las Vegas", "Reno", "Henderson"),
            3, 1, 36.1699, -115.1398, 88900, 89899,
            "Nevada POST Commission", "https://post.nv.gov",
            "Nevada Judiciary / Clark County Courts", "https://www.clarkcountycourts.us",
            "Nevada Public Records Act (NRS 239)", listOf("OR", "ID", "UT", "AZ", "CA"),
        ),
        UsStateInfo(
            "WY", "Wyoming", "Cheyenne", listOf("Cheyenne", "Casper", "Laramie"),
            3, 2, 41.1400, -104.8202, 82000, 83199,
            "Wyoming Peace Officer Standards (POST)", "https://wyomingpost.wyo.gov",
            "Wyoming Judicial Branch Court Records", "https://www.courts.state.wy.us",
            "Wyoming Public Records Act (W.S. 16-4-201)", listOf("MT", "SD", "NE", "CO", "UT", "ID"),
        ),
        UsStateInfo(
            "SD", "South Dakota", "Sioux Falls", listOf("Sioux Falls", "Rapid City", "Pierre"),
            3, 3, 43.5446, -96.7311, 57000, 57799,
            "SD Law Enforcement Officers Standards Commission", "https://atg.sd.gov/LawEnforcement/Training",
            "South Dakota Unified Judicial System", "https://ujs.sd.gov",
            "South Dakota Open Records Law", listOf("ND", "MN", "IA", "NE", "WY", "MT"),
        ),
        UsStateInfo(
            "IA", "Iowa", "Des Moines", listOf("Des Moines", "Cedar Rapids", "Iowa City"),
            3, 4, 41.5868, -93.6250, 50000, 52899,
            "Iowa Law Enforcement Academy Council", "https://ilea.iowa.gov",
            "Iowa Courts Online Docket Search", "https://www.iowacourts.state.ia.us",
            "Iowa Open Records Law (Chapter 22)", listOf("MN", "WI", "IL", "MO", "NE", "SD"),
        ),
        UsStateInfo(
            "IN", "Indiana", "Indianapolis", listOf("Indianapolis", "Fort Wayne", "South Bend"),
            3, 5, 39.7684, -86.1581, 46000, 47999,
            "Indiana Law Enforcement Training Board", "https://www.in.gov/ilea",
            "Indiana MyCase Public Court Search", "https://public.courts.in.gov/mycase",
            "Indiana Access to Public Records Act (APRA)", listOf("MI", "OH", "KY", "IL"),
        ),
        UsStateInfo(
            "OH", "Ohio", "Columbus", listOf("Columbus", "Cleveland", "Cincinnati"),
            3, 6, 39.9612, -82.9988, 43000, 45999,
            "Ohio Peace Officer Training Commission (OPOTC)", "https://www.ohioattorneygeneral.gov/Law-Enforcement/Ohio-Peace-Officer-Training-Academy",
            "Supreme Court of Ohio / County Clerk Portals", "https://www.supremecourt.ohio.gov",
            "Ohio Public Records Act (ORC 149.43)", listOf("MI", "PA", "WV", "KY", "IN"),
        ),
        UsStateInfo(
            "PA", "Pennsylvania", "Philadelphia", listOf("Philadelphia", "Pittsburgh", "Harrisburg"),
            3, 7, 39.9526, -75.1652, 15000, 19699,
            "PA Municipal Police Officers' Education (MPOETC)", "https://mpoetc.psp.pa.gov",
            "Unified Judicial System of PA Web Portal", "https://ujsportal.pacourts.us",
            "Pennsylvania Right-to-Know Law (RTKL)", listOf("NY", "NJ", "DE", "MD", "WV", "OH"),
        ),
        UsStateInfo(
            "NJ", "New Jersey", "Newark", listOf("Newark", "Jersey City", "Trenton"),
            3, 8, 40.7357, -74.1724, 7000, 8999,
            "NJ Attorney General Major Discipline Portal", "https://www.njoag.gov",
            "New Jersey Courts Public Access", "https://www.njcourts.gov",
            "New Jersey Open Public Records Act (OPRA)", listOf("NY", "PA", "DE"),
        ),
        UsStateInfo(
            "CT", "Connecticut", "Hartford", listOf("Hartford", "New Haven", "Bridgeport"),
            3, 9, 41.7658, -72.6734, 6000, 6999,
            "Connecticut POST Council Decertification List", "https://portal.ct.gov/POST",
            "Connecticut Judicial Branch Case Look-Up", "https://www.jud.ct.gov",
            "Connecticut Freedom of Information Act", listOf("NY", "MA", "RI"),
        ),

        UsStateInfo(
            "CA", "California", "Los Angeles", listOf("Los Angeles", "San Francisco", "San Diego", "Oakland", "Sacramento"),
            4, 0, 34.0522, -118.2437, 90000, 96199,
            "California POST SB 2 Decertification Portal", "https://post.ca.gov",
            "California Courts Superior Court Portals", "https://www.courts.ca.gov",
            "California Public Records Act (SB 1421 / SB 16)", listOf("OR", "NV", "AZ"),
        ),
        UsStateInfo(
            "UT", "Utah", "Salt Lake City", listOf("Salt Lake City", "Provo", "Ogden"),
            4, 1, 40.7608, -111.8910, 84000, 84799,
            "Utah POST Council Disciplinary Orders", "https://post.utah.gov",
            "Utah State Courts Xchange Public Search", "https://www.utcourts.gov",
            "Utah GRAMA Public Records Statute", listOf("ID", "WY", "CO", "NM", "AZ", "NV"),
        ),
        UsStateInfo(
            "CO", "Colorado", "Denver", listOf("Denver", "Aurora", "Colorado Springs", "Boulder"),
            4, 2, 39.7392, -104.9903, 80000, 81699,
            "Colorado POST SB20-217 Misconduct Database", "https://post.colorado.gov",
            "Colorado Judicial Branch Docket Search", "https://www.courts.state.co.us",
            "Colorado Open Records Act (CORA / CCJRA)", listOf("WY", "NE", "KS", "OK", "NM", "UT"),
        ),
        UsStateInfo(
            "NE", "Nebraska", "Omaha", listOf("Omaha", "Lincoln", "Bellevue"),
            4, 3, 41.2565, -95.9345, 68000, 69399,
            "Nebraska Police Standards Advisory Council", "https://ncc.nebraska.gov",
            "Nebraska Judicial Branch JUSTICE Search", "https://www.nebraska.gov/justice",
            "Nebraska Public Records Statutes", listOf("SD", "IA", "MO", "KS", "CO", "WY"),
        ),
        UsStateInfo(
            "MO", "Missouri", "St. Louis", listOf("St. Louis", "Kansas City", "Springfield"),
            4, 4, 38.6270, -90.1994, 63000, 65899,
            "Missouri DPS POST Program", "https://dps.mo.gov/dir/programs/post",
            "Missouri Courts Case.net", "https://www.courts.mo.gov/cnet",
            "Missouri Sunshine Law (Chapter 610)", listOf("IA", "IL", "KY", "TN", "AR", "OK", "KS", "NE"),
        ),
        UsStateInfo(
            "KY", "Kentucky", "Louisville", listOf("Louisville", "Lexington", "Frankfort"),
            4, 5, 38.2527, -85.7585, 40000, 42799,
            "Kentucky Law Enforcement Council (KLEC)", "https://klecs.ky.gov",
            "Kentucky Court of Justice KYeCourts", "https://kcoj.kycourts.net",
            "Kentucky Open Records Act (KRS 61.870)", listOf("IL", "IN", "OH", "WV", "VA", "TN", "MO"),
        ),
        UsStateInfo(
            "WV", "West Virginia", "Charleston", listOf("Charleston", "Huntington", "Morgantown"),
            4, 6, 38.3498, -81.6326, 24700, 26899,
            "WV Law Enforcement Professional Standards", "https://djcs.wv.gov",
            "West Virginia Judiciary Public Access", "https://www.courtswv.gov",
            "West Virginia Freedom of Information Act", listOf("OH", "PA", "MD", "VA", "KY"),
        ),
        UsStateInfo(
            "VA", "Virginia", "Richmond", listOf("Richmond", "Virginia Beach", "Arlington", "Norfolk"),
            4, 7, 37.5407, -77.4360, 22000, 24699,
            "Virginia DCJS Decertification Registry", "https://www.dcjs.virginia.gov",
            "Virginia Judicial System Online Case Info", "https://www.vacourts.gov",
            "Virginia Freedom of Information Act (VFOIA)", listOf("MD", "DC", "WV", "KY", "TN", "NC"),
        ),
        UsStateInfo(
            "MD", "Maryland", "Baltimore", listOf("Baltimore", "Silver Spring", "Annapolis"),
            4, 8, 39.2904, -76.6122, 20600, 21999,
            "Maryland Police Training & Standards Commission", "https://mdle.net",
            "Maryland Judiciary Case Search", "https://casesearch.courts.state.md.us",
            "Maryland Public Information Act (Anton's Law)", listOf("PA", "DE", "DC", "VA", "WV"),
        ),
        UsStateInfo(
            "DE", "Delaware", "Wilmington", listOf("Wilmington", "Dover", "Newark"),
            4, 9, 39.7391, -75.5398, 19700, 19999,
            "Delaware Police Officer Standards & Training", "https://post.delaware.gov",
            "Delaware Courts CourtConnect", "https://courtconnect.courts.delaware.gov",
            "Delaware Freedom of Information Act", listOf("PA", "NJ", "MD"),
        ),

        UsStateInfo(
            "AZ", "Arizona", "Phoenix", listOf("Phoenix", "Tucson", "Mesa", "Scottsdale"),
            5, 1, 33.4484, -112.0740, 85000, 86599,
            "Arizona POST Board Integrity Bulletins", "https://post.az.gov",
            "Arizona Judicial Branch Public Access", "https://apps.supremecourt.az.gov/publicaccess",
            "Arizona Public Records Law (A.R.S. § 39-121)", listOf("CA", "NV", "UT", "NM"),
        ),
        UsStateInfo(
            "NM", "New Mexico", "Albuquerque", listOf("Albuquerque", "Santa Fe", "Las Cruces"),
            5, 2, 35.0844, -106.6504, 87000, 88499,
            "New Mexico Law Enforcement Academy Board", "https://www.lea.nm.gov",
            "New Mexico Courts Case Lookup", "https://caselookup.nmcourts.gov",
            "NM Inspection of Public Records Act (IPRA)", listOf("AZ", "UT", "CO", "OK", "TX"),
        ),
        UsStateInfo(
            "KS", "Kansas", "Wichita", listOf("Wichita", "Kansas City", "Topeka"),
            5, 3, 37.6872, -97.3301, 66000, 67999,
            "Kansas Commission on Peace Officers' Standards (KSCPOST)", "https://www.kscpost.gov",
            "Kansas District Court Public Access Portal", "https://portal.kscourts.org",
            "Kansas Open Records Act (KORA)", listOf("NE", "MO", "OK", "CO"),
        ),
        UsStateInfo(
            "AR", "Arkansas", "Little Rock", listOf("Little Rock", "Fayetteville", "Fort Smith"),
            5, 4, 34.7465, -92.2896, 71600, 72999,
            "Arkansas CLEST Decertification Records", "https://www.dps.arkansas.gov/law-enforcement/clest",
            "Arkansas Judiciary CourtConnect", "https://caseinfo.arcourts.gov",
            "Arkansas Freedom of Information Act", listOf("MO", "TN", "MS", "LA", "TX", "OK"),
        ),
        UsStateInfo(
            "TN", "Tennessee", "Nashville", listOf("Nashville", "Memphis", "Knoxville"),
            5, 5, 36.1627, -86.7816, 37000, 38599,
            "Tennessee POST Commission Decertifications", "https://www.tn.gov/commerce/post.html",
            "Tennessee Administrative Office of the Courts", "https://www.tncourts.gov",
            "Tennessee Public Records Act", listOf("KY", "VA", "NC", "GA", "AL", "MS", "AR", "MO"),
        ),
        UsStateInfo(
            "NC", "North Carolina", "Charlotte", listOf("Charlotte", "Raleigh", "Durham"),
            5, 6, 35.2271, -80.8431, 27000, 28999,
            "NC DOJ Criminal Justice Standards Division", "https://ncdoj.gov/law-enforcement-training/criminal-justice",
            "North Carolina Judicial Branch eCourts", "https://portal-nc.tylertech.cloud/Portal",
            "North Carolina Public Records Law", listOf("VA", "TN", "GA", "SC"),
        ),
        UsStateInfo(
            "SC", "South Carolina", "Charleston", listOf("Charleston", "Columbia", "Greenville"),
            5, 7, 32.7765, -79.9311, 29000, 29999,
            "SC Criminal Justice Academy / Law Enforcement Council", "https://sccja.sc.gov",
            "South Carolina Judicial Public Index", "https://www.sccourts.org/caseSearch",
            "South Carolina Freedom of Information Act", listOf("NC", "GA"),
        ),
        UsStateInfo(
            "DC", "District of Columbia", "Washington", listOf("Washington"),
            5, 8, 38.9072, -77.0369, 20000, 20599,
            "DC Office of Police Complaints (OPC)", "https://policecomplaints.dc.gov",
            "DC Superior Court eAccess Portal", "https://portal-dc.tylertech.cloud/Portal",
            "DC Freedom of Information Act", listOf("MD", "VA"),
        ),

        UsStateInfo(
            "OK", "Oklahoma", "Oklahoma City", listOf("Oklahoma City", "Tulsa", "Norman"),
            6, 3, 35.4676, -97.5164, 73000, 74999,
            "Oklahoma CLEET Certification & Revocations", "https://oklahoma.gov/cleet.html",
            "Oklahoma State Courts Network (OSCN)", "https://www.oscn.net/dockets",
            "Oklahoma Open Records Act", listOf("KS", "MO", "AR", "TX", "NM", "CO"),
        ),
        UsStateInfo(
            "LA", "Louisiana", "New Orleans", listOf("New Orleans", "Baton Rouge", "Shreveport"),
            6, 4, 29.9511, -90.0715, 70000, 71499,
            "Louisiana POST Council / LLEAD Index", "https://llead.co",
            "Louisiana Supreme Court & Parish Portals", "https://www.lasc.org",
            "Louisiana Public Records Act (R.S. 44:1)", listOf("AR", "MS", "TX"),
        ),
        UsStateInfo(
            "MS", "Mississippi", "Jackson", listOf("Jackson", "Gulfport", "Biloxi"),
            6, 5, 32.2988, -90.1848, 38600, 39799,
            "Mississippi Board on Law Enforcement Standards", "https://www.dps.ms.gov/law-enforcement-standards-and-training",
            "Mississippi Electronic Courts (MEC)", "https://courts.ms.gov",
            "Mississippi Public Records Act", listOf("TN", "AL", "LA", "AR"),
        ),
        UsStateInfo(
            "AL", "Alabama", "Birmingham", listOf("Birmingham", "Montgomery", "Mobile"),
            6, 6, 33.5186, -86.8104, 35000, 36999,
            "Alabama Peace Officers' Standards (APOSTC)", "https://www.apostc.alabama.gov",
            "Alabama Alacourt Public Access", "https://v2.alacourt.com",
            "Alabama Open Records Law", listOf("TN", "GA", "FL", "MS"),
        ),
        UsStateInfo(
            "GA", "Georgia", "Atlanta", listOf("Atlanta", "Savannah", "Augusta"),
            6, 7, 33.7490, -84.3880, 30000, 31999,
            "Georgia POST Council Officer History", "https://gapost.org",
            "Georgia Superior Court Clerks' Authority", "https://www.gsccca.org",
            "Georgia Open Records Act (O.C.G.A. § 50-18-70)", listOf("TN", "NC", "SC", "FL", "AL"),
        ),

        UsStateInfo(
            "HI", "Hawaii", "Honolulu", listOf("Honolulu", "Hilo", "Kailua"),
            7, 0, 21.3069, -157.8583, 96700, 96899,
            "Hawaii Law Enforcement Standards Board", "https://ag.hawaii.gov",
            "Hawaii State Judiciary eCourt Kokua", "https://www.courts.state.hi.us",
            "Hawaii Uniform Information Practices Act (UIPA)", listOf("CA", "WA", "AK"),
        ),
        UsStateInfo(
            "TX", "Texas", "Austin", listOf("Austin", "Houston", "Dallas", "San Antonio", "El Paso"),
            7, 3, 30.2672, -97.7431, 75000, 79999,
            "Texas Commission on Law Enforcement (TCOLE)", "https://www.tcole.texas.gov",
            "Texas Courts Online & County Dockets", "https://www.txcourts.gov",
            "Texas Public Information Act (TPIA)", listOf("NM", "OK", "AR", "LA"),
        ),
        UsStateInfo(
            "FL", "Florida", "Miami", listOf("Miami", "Orlando", "Tampa", "Jacksonville"),
            7, 8, 25.7617, -80.1918, 32000, 34999,
            "Florida FDLE CJSTC Officer Discipline", "https://www.fdle.state.fl.us",
            "Florida Courts E-Filing & County Clerks", "https://www.flcourts.gov",
            "Florida Sunshine Law (Chapter 119)", listOf("GA", "AL"),
        ),
    )

    val byCode: Map<String, UsStateInfo> = allStates.associateBy { it.code }

    val sortedByName: List<UsStateInfo> = allStates.sortedBy { it.name }

    fun findByNameOrCode(query: String): UsStateInfo? {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return null
        return byCode[trimmed.uppercase()]
            ?: allStates.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
            ?: allStates.firstOrNull { it.name.startsWith(trimmed, ignoreCase = true) }
    }

    fun findByZip(zip: String): UsStateInfo? {
        val digits = zip.filter { it.isDigit() }
        if (digits.length < 5) return null
        val numeric = digits.take(5).toIntOrNull() ?: return null
        return allStates.firstOrNull { numeric in it.zipMin..it.zipMax }
    }

    fun findByZipOrNearest(zip: String): UsStateInfo? {
        findByZip(zip)?.let { return it }
        val digits = zip.filter { it.isDigit() }
        if (digits.length < 5) return null
        val numeric = digits.take(5).toIntOrNull() ?: return null
        return allStates.minByOrNull { state ->
            when {
                numeric < state.zipMin -> state.zipMin - numeric
                numeric > state.zipMax -> numeric - state.zipMax
                else -> 0
            }
        }
    }

    fun searchSuggestions(query: String): List<LocationSuggestion> {
        val q = query.trim()
        if (q.isEmpty()) {
            return listOf("TX", "CA", "NY", "IL", "FL", "WA", "GA", "CO", "AZ", "MA")
                .mapNotNull { byCode[it] }
                .map {
                    LocationSuggestion(
                        city = it.primaryCity,
                        stateCode = it.code,
                        stateName = it.name,
                        zipHint = it.zipMin.toString().padStart(5, '0'),
                    )
                }
        }
        val results = mutableListOf<LocationSuggestion>()
        if (q.all { it.isDigit() } && q.length >= 3) {
            val paddedMin = q.padEnd(5, '0').toIntOrNull()
            if (paddedMin != null) {
                val zipMatchedStates = allStates.filter { state ->
                    val stateZipMinStr = state.zipMin.toString().padStart(5, '0')
                    val stateZipMaxStr = state.zipMax.toString().padStart(5, '0')
                    paddedMin in state.zipMin..state.zipMax ||
                        stateZipMinStr.startsWith(q) ||
                        stateZipMaxStr.startsWith(q)
                }
                val resolvedStates = zipMatchedStates.ifEmpty {
                    listOfNotNull(if (q.length == 5) findByZipOrNearest(q) else null)
                }
                resolvedStates.forEach { state ->
                    results.add(
                        LocationSuggestion(
                            city = if (q.length == 5) null else state.primaryCity,
                            stateCode = state.code,
                            stateName = state.name,
                            zipHint = if (q.length == 5) q else state.zipMin.toString().padStart(5, '0'),
                        )
                    )
                }
            }
        }
        allStates.forEach { state ->
            val stateMatches = state.code.equals(q, ignoreCase = true) || state.name.contains(q, ignoreCase = true)
            if (stateMatches) {
                results.add(
                    LocationSuggestion(
                        city = null,
                        stateCode = state.code,
                        stateName = state.name,
                        zipHint = null,
                    )
                )
            }
            state.majorCities.forEach { city ->
                if (city.contains(q, ignoreCase = true) || stateMatches) {
                    results.add(
                        LocationSuggestion(
                            city = city,
                            stateCode = state.code,
                            stateName = state.name,
                            zipHint = null,
                        )
                    )
                }
            }
        }
        return results.distinctBy { "${it.city ?: ""}|${it.stateCode}|${it.zipHint ?: ""}" }.take(20)
    }
}

data class LocationSuggestion(
    val city: String?,
    val stateCode: String,
    val stateName: String,
    val zipHint: String?,
) {
    val label: String
        get() = when {
            city != null && zipHint != null -> "$city, $stateCode ($zipHint)"
            city != null -> "$city, $stateCode"
            zipHint != null -> "ZIP $zipHint · $stateName ($stateCode)"
            else -> "$stateName ($stateCode) — Statewide"
        }
}
