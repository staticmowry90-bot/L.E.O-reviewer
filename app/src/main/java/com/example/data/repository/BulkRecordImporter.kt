package com.example.data.repository

import com.example.data.catalog.UsStatesCatalog
import com.example.data.model.CaseStatus
import com.example.data.model.EmploymentStatus
import com.example.data.model.EvidentiaryStatus
import com.example.data.model.IncidentCategory
import com.example.data.model.SourceOrigin
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BulkRecordRow(
    val fullName: String,
    val badgeNumber: String,
    val department: String,
    val city: String,
    val stateCode: String,
    val zipCode: String,
    val rank: String,
    val employmentStatus: EmploymentStatus,
    val category: IncidentCategory,
    val incidentTitle: String,
    val date: String,
    val docketNumber: String,
    val caseStatus: CaseStatus,
    val verificationStatus: EvidentiaryStatus,
    val summary: String,
    val dvChargeDetail: String = "",
    val lautenbergFlag: Boolean = false,
    val sourceOrigin: SourceOrigin,
    val sourceTitle: String,
    val sourcePublisher: String,
    val sourceUrl: String,
)

data class BulkParseResult(
    val formatDetected: String,
    val validRows: List<BulkRecordRow>,
    val rowErrors: List<String>,
)

object BulkRecordImporter {

    const val SAMPLE_CSV_TEMPLATE: String =
        "officer_name,badge_number,department,city,state_code,zip_code,category,incident_title,date,docket_number,case_status,verification_status,summary,source_origin,source_title,source_publisher,source_url\n" +
            "\"Evan M. Cote\",\"APD-118\",\"Auburn Police Department\",\"Auburn\",\"ME\",\"04210\",\"OUI_DUI\",\"Off-Duty OUI Conviction & MCJA Board Review\",\"2024-11-12\",\"ANDCD-CR-2024-02104\",\"CONVICTED\",\"CONVICTED_DECERTIFIED\",\"Convicted in Androscoggin Unified Criminal Docket; reported to MCJA Board of Trustees in Vassalboro.\",\"OFFICIAL_PUBLIC_RECORD\",\"MCJA Disciplinary & Maine Court Docket\",\"Maine Criminal Justice Academy\",\"https://www.maine.gov/dps/mcja\"\n" +
            "\"Hannah R. Libby\",\"SPD-204\",\"South Portland Police Department\",\"South Portland\",\"ME\",\"04106\",\"EXCESSIVE_FORCE\",\"FOAA Release — Substantiated Restraint Policy Violation\",\"2024-09-03\",\"IA-SPPD-2024-014\",\"SUSTAINED\",\"SUBSTANTIATED_SETTLED\",\"Disciplinary record released under Maine FOAA following internal affairs use-of-force review.\",\"SOCIAL_MEDIA_VIDEO\",\"Portland Press Herald FOAA Misconduct Archive\",\"Portland Press Herald\",\"https://www.pressherald.com/\""

    const val SAMPLE_JSON_TEMPLATE: String = """[
  {
    "officer_name": "Evan M. Cote",
    "badge_number": "APD-118",
    "department": "Auburn Police Department",
    "city": "Auburn",
    "state_code": "ME",
    "zip_code": "04210",
    "category": "OUI_DUI",
    "incident_title": "Off-Duty OUI Conviction & MCJA Board Review",
    "date": "2024-11-12",
    "docket_number": "ANDCD-CR-2024-02104",
    "case_status": "CONVICTED",
    "verification_status": "CONVICTED_DECERTIFIED",
    "summary": "Convicted in Androscoggin Unified Criminal Docket; reported to MCJA Board of Trustees in Vassalboro.",
    "source_origin": "OFFICIAL_PUBLIC_RECORD",
    "source_title": "MCJA Disciplinary & Maine Court Docket",
    "source_publisher": "Maine Criminal Justice Academy",
    "source_url": "https://www.maine.gov/dps/mcja"
  }
]"""

    fun parse(rawInput: String): BulkParseResult {
        val trimmed = rawInput.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty()) {
            return BulkParseResult("Empty", emptyList(), listOf("Paste CSV or JSON rows, or load a file first."))
        }
        return if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            parseJson(trimmed)
        } else {
            parseCsv(trimmed)
        }
    }

    private fun parseJson(jsonText: String): BulkParseResult {
        val valid = mutableListOf<BulkRecordRow>()
        val errors = mutableListOf<String>()
        try {
            val array: JSONArray = if (jsonText.startsWith("[")) {
                JSONArray(jsonText)
            } else {
                val root = JSONObject(jsonText)
                when {
                    root.has("records") -> root.getJSONArray("records")
                    root.has("officers") -> root.getJSONArray("officers")
                    root.has("rows") -> root.getJSONArray("rows")
                    else -> JSONArray().put(root)
                }
            }
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i)
                if (obj == null) {
                    errors.add("Row ${i + 1}: Expected JSON object.")
                    continue
                }
                val map = mutableMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.opt(k)
                    if (v != null && v != JSONObject.NULL) {
                        map[normalizeHeader(k)] = v.toString().trim()
                    }
                }
                validateAndBuildRow(i + 1, map, valid, errors)
            }
        } catch (e: Exception) {
            errors.add("Invalid JSON syntax: ${e.message ?: "Unable to parse JSON."}")
        }
        return BulkParseResult("JSON", valid, errors)
    }

    private fun parseCsv(csvText: String): BulkParseResult {
        val rows = parseRfc4180Csv(csvText)
        if (rows.size < 2) {
            return BulkParseResult(
                "CSV",
                emptyList(),
                listOf("CSV requires a header row and at least one data row with a source_url column."),
            )
        }
        val headers = rows.first().map { normalizeHeader(it) }
        val hasUrlHeader = headers.any { it in URL_KEYS }
        if (!hasUrlHeader) {
            return BulkParseResult(
                "CSV",
                emptyList(),
                listOf("Missing required source citation URL column (e.g. source_url, url, or citation_url)."),
            )
        }

        val valid = mutableListOf<BulkRecordRow>()
        val errors = mutableListOf<String>()
        for (idx in 1 until rows.size) {
            val cols = rows[idx]
            if (cols.all { it.isBlank() }) continue
            val map = mutableMapOf<String, String>()
            headers.forEachIndexed { colIndex, header ->
                if (header.isNotBlank() && colIndex < cols.size) {
                    map[header] = cols[colIndex].trim()
                }
            }
            validateAndBuildRow(idx + 1, map, valid, errors)
        }
        return BulkParseResult("CSV", valid, errors)
    }

    private fun validateAndBuildRow(
        rowNumber: Int,
        map: Map<String, String>,
        validOut: MutableList<BulkRecordRow>,
        errorsOut: MutableList<String>,
    ) {
        val name = firstValue(map, NAME_KEYS)
        val department = firstValue(map, DEPT_KEYS)
        val rawState = firstValue(map, STATE_KEYS).uppercase()
        val stateInfo = UsStatesCatalog.byCode[rawState] ?: UsStatesCatalog.findByNameOrCode(rawState)
        val stateCode = stateInfo?.code.orEmpty()
        val city = firstValue(map, CITY_KEYS).ifBlank { stateInfo?.primaryCity.orEmpty() }
        val zip = firstValue(map, ZIP_KEYS).filter { it.isDigit() }.take(5).ifBlank {
            stateInfo?.zipMin?.toString()?.padStart(5, '0') ?: "00000"
        }
        val title = firstValue(map, TITLE_KEYS)
        val summary = firstValue(map, SUMMARY_KEYS).ifBlank { title }
        val sourceUrl = firstValue(map, URL_KEYS)

        if (name.isBlank()) {
            errorsOut.add("Row $rowNumber: Missing officer_name.")
            return
        }
        if (department.isBlank()) {
            errorsOut.add("Row $rowNumber ($name): Missing department.")
            return
        }
        if (stateCode.isBlank()) {
            errorsOut.add("Row $rowNumber ($name): Invalid or missing U.S. state_code.")
            return
        }
        if (title.isBlank()) {
            errorsOut.add("Row $rowNumber ($name): Missing incident_title.")
            return
        }
        if (!CivicRepository.isValidPublicUrl(sourceUrl)) {
            errorsOut.add("Row $rowNumber ($name): Valid source_url citation is required for every row.")
            return
        }

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val caseStatus = parseCaseStatus(firstValue(map, STATUS_KEYS))
        val empStatus = parseEmploymentStatus(firstValue(map, EMP_STATUS_KEYS), caseStatus)
        val sourceOrigin = parseSourceOrigin(firstValue(map, ORIGIN_KEYS))
        val verificationStatus = EvidentiaryStatus.infer(
            explicitKey = firstValue(map, VERIFICATION_KEYS),
            caseStatus = caseStatus,
            employmentStatus = empStatus,
        )

        validOut.add(
            BulkRecordRow(
                fullName = name,
                badgeNumber = firstValue(map, BADGE_KEYS).ifBlank { "UNLISTED" },
                department = department,
                city = city.ifBlank { "Statewide" },
                stateCode = stateCode,
                zipCode = zip,
                rank = firstValue(map, RANK_KEYS).ifBlank { "Officer" },
                employmentStatus = empStatus,
                category = parseCategory(firstValue(map, CATEGORY_KEYS)),
                incidentTitle = title,
                date = firstValue(map, DATE_KEYS).ifBlank { today },
                docketNumber = firstValue(map, DOCKET_KEYS).ifBlank { "IMPORT-${today.replace("-", "")}" },
                caseStatus = caseStatus,
                verificationStatus = verificationStatus,
                summary = summary,
                dvChargeDetail = firstValue(map, DV_DETAIL_KEYS),
                lautenbergFlag = parseBooleanFlag(firstValue(map, LAUTENBERG_KEYS)),
                sourceOrigin = sourceOrigin,
                sourceTitle = firstValue(map, SOURCE_TITLE_KEYS).ifBlank { title },
                sourcePublisher = firstValue(map, PUBLISHER_KEYS).ifBlank { "Imported Public Record" },
                sourceUrl = CivicRepository.normalizeUrl(sourceUrl),
            )
        )
    }

    private fun parseBooleanFlag(raw: String): Boolean {
        val norm = raw.trim().lowercase()
        return norm == "true" || norm == "1" || norm == "yes" || norm == "y"
    }

    private fun parseRfc4180Csv(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(field.toString())
                        field.clear()
                    }
                    '\r' -> {
                        if (i + 1 < input.length && input[i + 1] == '\n') i++
                        currentRow.add(field.toString())
                        field.clear()
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.clear()
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> field.append(c)
                }
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow.toList())
        }
        return rows
    }

    private fun normalizeHeader(raw: String): String =
        raw.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

    private fun firstValue(map: Map<String, String>, keys: List<String>): String =
        keys.firstNotNullOfOrNull { k -> map[k]?.takeIf { it.isNotBlank() } }.orEmpty()

    private fun parseCategory(raw: String): IncidentCategory {
        val u = raw.trim().uppercase()
        return when {
            u.contains("FORCE") || u.contains("VIOLEN") -> IncidentCategory.EXCESSIVE_FORCE
            u.contains("OUI") || u.contains("DUI") || u.contains("DWI") -> IncidentCategory.OUI_DUI
            u.contains("DOMEST") -> IncidentCategory.DOMESTIC_VIOLENCE
            u.contains("COURT") || u.contains("LAWSUIT") || u.contains("1983") -> IncidentCategory.COURT_CASE
            u.isNotBlank() -> IncidentCategory.fromKey(u)
            else -> IncidentCategory.POLICY_VIOLATION
        }
    }

    private fun parseCaseStatus(raw: String): CaseStatus {
        val u = raw.trim().uppercase()
        return when {
            u.contains("CONVICT") || u.contains("GUILTY") -> CaseStatus.CONVICTED
            u.contains("SETTL") -> CaseStatus.SETTLED
            u.contains("SUSTAIN") || u.contains("SUBSTAN") -> CaseStatus.SUSTAINED
            u.contains("ACQUIT") -> CaseStatus.ACQUITTED
            u.contains("INVESTIG") || u.contains("REVIEW") -> CaseStatus.UNDER_INVESTIGATION
            else -> CaseStatus.PENDING
        }
    }

    private fun parseEmploymentStatus(raw: String, caseStatus: CaseStatus): EmploymentStatus {
        if (raw.isNotBlank()) return EmploymentStatus.fromKey(raw)
        return when (caseStatus) {
            CaseStatus.CONVICTED -> EmploymentStatus.DECERTIFIED
            CaseStatus.SUSTAINED -> EmploymentStatus.SUSPENDED
            else -> EmploymentStatus.ACTIVE_DUTY
        }
    }

    private fun parseSourceOrigin(raw: String): SourceOrigin {
        val u = raw.trim().uppercase()
        return when {
            u.contains("OFFICIAL") || u.contains("COURT") || u.contains("FOIA") || u.contains("FOAA") || u.contains("MCJA") || u.contains("POST") ->
                SourceOrigin.OFFICIAL_PUBLIC_RECORD
            u.contains("DATA") || u.contains("BRADY") || u.contains("OVERSIGHT") ->
                SourceOrigin.ACCOUNTABILITY_DATABASE
            else -> SourceOrigin.SOCIAL_MEDIA_VIDEO
        }
    }

    private val NAME_KEYS = listOf("officer_name", "full_name", "fullname", "name", "officer")
    private val BADGE_KEYS = listOf("badge_number", "badgenumber", "badge", "badge_no")
    private val DEPT_KEYS = listOf("department", "agency", "law_enforcement_agency")
    private val CITY_KEYS = listOf("city", "municipality", "town")
    private val STATE_KEYS = listOf("state_code", "statecode", "state")
    private val ZIP_KEYS = listOf("zip_code", "zipcode", "zip", "postal_code")
    private val RANK_KEYS = listOf("rank", "title_rank")
    private val EMP_STATUS_KEYS = listOf("employment_status", "employmentstatus")
    private val CATEGORY_KEYS = listOf("category", "incident_category", "offense_type")
    private val TITLE_KEYS = listOf("incident_title", "incidenttitle", "title", "headline", "incident")
    private val DATE_KEYS = listOf("date", "incident_date")
    private val DOCKET_KEYS = listOf("docket_number", "docketnumber", "docket", "case_number")
    private val STATUS_KEYS = listOf("case_status", "casestatus", "status", "outcome")
    private val VERIFICATION_KEYS = listOf("verification_status", "verificationstatus", "evidentiary_status", "verification_tier")
    private val SUMMARY_KEYS = listOf("summary", "description", "details", "notes")
    private val DV_DETAIL_KEYS = listOf("dv_charge_detail", "dvchargedetail", "dv_detail", "pfa_detail", "restraining_order")
    private val LAUTENBERG_KEYS = listOf("lautenberg_flag", "lautenbergflag", "lautenberg", "firearm_prohibition")
    private val ORIGIN_KEYS = listOf("source_origin", "sourceorigin", "origin", "source_type")
    private val SOURCE_TITLE_KEYS = listOf("source_title", "sourcetitle", "citation_title")
    private val PUBLISHER_KEYS = listOf("source_publisher", "sourcepublisher", "publisher", "outlet")
    private val URL_KEYS = listOf("source_url", "sourceurl", "citation_url", "url", "link", "reference_url")
}
