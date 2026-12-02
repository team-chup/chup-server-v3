package team.themoment.thup.domain.program.service

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.support.program
import java.time.LocalDateTime
import java.util.Optional

class ProgramServiceTest :
    DescribeSpec({
        val programRepository = mockk<ProgramRepository>()
        val createService = CreateProgramService(programRepository)
        val modifyService = ModifyProgramService(programRepository)

        val startAt = LocalDateTime.of(2026, 12, 10, 14, 0)

        beforeEach {
            clearAllMocks(answers = false)
            every { programRepository.save(any<ProgramJpaEntity>()) } answers { firstArg() }
        }

        describe("프로그램 등록") {
            it("신청 인원을 생략하면 0명으로 등록하고 남은자리는 정원과 같다") {
                val response = createService.execute(" 모의면접 ", startAt, 20, null)

                response.title shouldBe "모의면접"
                response.enrolledCount shouldBe 0
                response.remainingSeats shouldBe 20
                verify(exactly = 1) { programRepository.save(any<ProgramJpaEntity>()) }
            }

            it("제목이 비어 있으면 400을 반환한다") {
                val exception = shouldThrow<ExpectedException> { createService.execute("  ", startAt, 20, null) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }

            it("일시가 없으면 400을 반환한다") {
                val exception = shouldThrow<ExpectedException> { createService.execute("모의면접", null, 20, null) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }

            it("정원이 1명 미만이면 400을 반환한다") {
                val exception = shouldThrow<ExpectedException> { createService.execute("모의면접", startAt, 0, null) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }

            it("신청 인원이 정원을 넘으면 400을 반환한다") {
                val exception = shouldThrow<ExpectedException> { createService.execute("모의면접", startAt, 10, 11) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }
        }

        describe("프로그램 수정") {
            it("신청 인원을 생략하면 기존 값을 유지한다") {
                val existing = program(id = 30L, capacity = 20, enrolledCount = 5)
                every { programRepository.findById(30L) } returns Optional.of(existing)

                val response = modifyService.execute(30L, "취업 특강", startAt, 30, null)

                response.title shouldBe "취업 특강"
                response.capacity shouldBe 30
                response.enrolledCount shouldBe 5
                response.remainingSeats shouldBe 25
            }

            it("정원을 기존 신청 인원보다 적게 줄이면 400을 반환한다") {
                every { programRepository.findById(30L) } returns Optional.of(program(id = 30L, capacity = 20, enrolledCount = 15))

                val exception = shouldThrow<ExpectedException> { modifyService.execute(30L, "모의면접", startAt, 10, null) }

                exception.statusCode shouldBe HttpStatus.BAD_REQUEST
            }

            it("존재하지 않는 프로그램이면 404를 반환한다") {
                every { programRepository.findById(99L) } returns Optional.empty()

                val exception = shouldThrow<ExpectedException> { modifyService.execute(99L, "모의면접", startAt, 10, null) }

                exception.statusCode shouldBe HttpStatus.NOT_FOUND
            }
        }
    })
