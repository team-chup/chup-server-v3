package team.themoment.thup.domain.program.entity

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import team.themoment.thup.domain.program.entity.constant.ProgramType

class ProgramTypeConverterTest :
    FunSpec({
        val converter = ProgramTypeConverter()

        test("유형을 enum 이름으로 저장하고 그대로 읽는다") {
            ProgramType.entries.forEach {
                converter.convertToDatabaseColumn(it) shouldBe it.name
                converter.convertToEntityAttribute(it.name) shouldBe it
            }
        }

        test("자유 문자열로 저장된 한글 유형은 맞는 유형으로 읽는다") {
            converter.convertToEntityAttribute("특강") shouldBe ProgramType.LECTURE
            converter.convertToEntityAttribute("멘토링") shouldBe ProgramType.MENTORING
            converter.convertToEntityAttribute("모의면접") shouldBe ProgramType.MOCK_INTERVIEW
            converter.convertToEntityAttribute(" 기업설명회 ") shouldBe ProgramType.COMPANY_BRIEFING
        }

        test("모르는 값은 ETC로, 값이 없으면 null로 읽는다") {
            converter.convertToEntityAttribute("기타") shouldBe ProgramType.ETC
            converter.convertToEntityAttribute("취업 캠프") shouldBe ProgramType.ETC
            converter.convertToEntityAttribute(null) shouldBe null
            converter.convertToDatabaseColumn(null) shouldBe null
        }
    })
