package team.themoment.thup.domain.program.entity

import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter
import team.themoment.thup.domain.program.entity.constant.ProgramType

/**
 * 유형이 자유 문자열이던 때 저장된 값도 읽을 수 있게 한다.
 * 행이 다시 저장되면 읽은 값으로 덮어쓰므로, 한글 이름은 ETC로 뭉개지 않고 맞는 유형으로 바꾼다.
 */
@Converter
class ProgramTypeConverter : AttributeConverter<ProgramType, String> {
    override fun convertToDatabaseColumn(attribute: ProgramType?): String? = attribute?.name

    override fun convertToEntityAttribute(dbData: String?): ProgramType? {
        val value = dbData?.trim() ?: return null
        return ProgramType.entries.find { it.name == value } ?: LEGACY_NAMES[value] ?: ProgramType.ETC
    }

    companion object {
        private val LEGACY_NAMES =
            mapOf(
                "특강" to ProgramType.LECTURE,
                "멘토링" to ProgramType.MENTORING,
                "모의면접" to ProgramType.MOCK_INTERVIEW,
                "기업설명회" to ProgramType.COMPANY_BRIEFING,
            )
    }
}
