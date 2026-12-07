package team.themoment.thup.domain.program.entity

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ProgramTargetGradesConverterTest :
    FunSpec({
        val converter = ProgramTargetGradesConverter()

        test("기존 대상 학년 저장 형식을 그대로 읽고 쓴다") {
            converter.convertToEntityAttribute("1,2,3") shouldBe listOf(1, 2, 3)
            converter.convertToDatabaseColumn(listOf(1, 2, 3)) shouldBe "1,2,3"
        }

        test("유효한 학년을 보존하며 잘못된 값을 무시한다") {
            converter.convertToEntityAttribute("1,x,3") shouldBe listOf(1, 3)
            converter.convertToEntityAttribute("0,4,x") shouldBe emptyList()
        }

        test("대상 제한이 없는 저장값과 유효한 대상이 없는 저장값을 구분한다") {
            converter.convertToEntityAttribute(null) shouldBe null
            converter.convertToDatabaseColumn(null) shouldBe null
            converter.convertToEntityAttribute("") shouldBe emptyList()
            converter.convertToDatabaseColumn(emptyList()) shouldBe ""
        }
    })
