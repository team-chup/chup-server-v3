package team.themoment.thup.domain.program.entity

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.support.program

class ProgramJpaEntityTest :
    DescribeSpec({
        describe("enroll") {
            it("정원이 남아 있으면 확정 인원을 1 늘린다") {
                val target = program(capacity = 20, enrolledCount = 5)

                target.enroll()

                target.enrolledCount shouldBe 6
            }

            it("정원이 찼으면 409를 반환하고 확정 인원을 늘리지 않는다") {
                val target = program(capacity = 10, enrolledCount = 10)

                val exception = shouldThrow<ExpectedException> { target.enroll() }

                exception.statusCode shouldBe HttpStatus.CONFLICT
                target.enrolledCount shouldBe 10
            }
        }

        describe("unenroll") {
            it("확정 인원을 1 줄인다") {
                val target = program(capacity = 20, enrolledCount = 5)

                target.unenroll()

                target.enrolledCount shouldBe 4
            }

            it("확정 인원이 0이면 예외를 던지고 음수로 내려가지 않는다") {
                val target = program(capacity = 20, enrolledCount = 0)

                shouldThrow<IllegalStateException> { target.unenroll() }

                target.enrolledCount shouldBe 0
            }
        }
    })
