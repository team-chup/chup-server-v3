package team.themoment.thup.domain.program.entity

import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter
import team.themoment.thup.domain.program.entity.constant.ProgramType

/**
 * 유형이 자유 문자열이던 때 저장된 값도 읽을 수 있게 하는 안전장치다.
 * 읽을 때만 변환하므로 DB의 옛 값은 그대로 남고, 저장된 값으로 비교하는 유형 필터에는 나오지 않는다. 옛 값은 SQL로 따로 정리해야 한다.
 * 다른 필드가 수정되어 행이 저장될 때는 읽은 값으로 덮어쓰므로, 한글 이름은 ETC로 뭉개지 않고 맞는 유형으로 바꾼다.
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
