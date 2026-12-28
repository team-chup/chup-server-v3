package team.themoment.thup.domain.program.entity

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.entity.constant.ProgramRecruitmentStatus
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.support.program
import java.time.LocalDateTime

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

        describe("recruitmentStatusAt") {
            val now = LocalDateTime.of(2026, 12, 10, 12, 0)

            it("신청 마감 전이면 모집중이다") {
                val target = program(startAt = now.plusDays(3), details = ProgramDetails(applicationEndAt = now.plusDays(1)))

                target.recruitmentStatusAt(now) shouldBe ProgramRecruitmentStatus.OPEN
            }

            it("신청 시작 전이어도 모집중으로 보되 신청은 받지 않는다") {
                val target =
                    program(
                        startAt = now.plusDays(3),
                        details = ProgramDetails(applicationStartAt = now.plusHours(1), applicationEndAt = now.plusDays(1)),
                    )

                target.recruitmentStatusAt(now) shouldBe ProgramRecruitmentStatus.OPEN
                target.acceptsApplicationsAt(now) shouldBe false
            }

            it("신청 마감이 지나면 저장된 상태가 모집중이어도 마감이다") {
                val target = program(startAt = now.plusDays(3), details = ProgramDetails(applicationEndAt = now))

                target.recruitmentStatusAt(now) shouldBe ProgramRecruitmentStatus.CLOSED
                target.acceptsApplicationsAt(now) shouldBe false
            }

            it("관리자가 마감한 프로그램은 신청 마감 전이어도 마감이다") {
                program(startAt = now.plusDays(3), status = ProgramStatus.CLOSED).recruitmentStatusAt(now) shouldBe
                    ProgramRecruitmentStatus.CLOSED
            }

            it("프로그램이 시작하면 종료다") {
                program(startAt = now, status = ProgramStatus.CLOSED).recruitmentStatusAt(now) shouldBe ProgramRecruitmentStatus.ENDED
                program(startAt = now.minusDays(1)).recruitmentStatusAt(now) shouldBe ProgramRecruitmentStatus.ENDED
            }

            it("취소된 프로그램은 신청을 받지 않는다") {
                val target = program(startAt = now.plusDays(3), status = ProgramStatus.CANCELLED)

                target.recruitmentStatusAt(now) shouldBe ProgramRecruitmentStatus.CLOSED
                target.acceptsApplicationsAt(now) shouldBe false
            }
        }

        describe("isTargetGrade") {
            it("대상 학년을 정하지 않았으면 모든 학년이 대상이다") {
                program().isTargetGrade(1) shouldBe true
                program().isTargetGrade(null) shouldBe true
            }

            it("대상 학년에 없는 학년이나 학년 정보가 없는 학생은 대상이 아니다") {
                val target = program(details = ProgramDetails(targetGrades = listOf(2, 3)))

                target.isTargetGrade(3) shouldBe true
                target.isTargetGrade(1) shouldBe false
                target.isTargetGrade(null) shouldBe false
            }
        }
    })
