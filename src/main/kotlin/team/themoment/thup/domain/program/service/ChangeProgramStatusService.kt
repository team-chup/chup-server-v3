package team.themoment.thup.domain.program.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.ProgramResponse
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.global.time.AppTimeZone
import java.time.LocalDateTime

@Service
class ChangeProgramStatusService(
    private val programs: ProgramRepository,
    private val applications: ProgramApplicationRepository,
    private val attachments: ProgramAttachments,
) {
    @Transactional
    fun execute(
        programId: Long,
        status: ProgramStatus,
    ): ProgramResponse {
        val program =
            programs.findByIdForUpdate(programId)
                ?: throw ExpectedException("프로그램을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
        if (program.status != status) {
            if (program.status in setOf(ProgramStatus.CANCELLED, ProgramStatus.ENDED) ||
                status == ProgramStatus.OPEN &&
                !program.startAt.isAfter(LocalDateTime.now(AppTimeZone.KST))
            ) {
                throw ExpectedException("현재 프로그램 상태에서는 요청한 상태로 변경할 수 없습니다.", HttpStatus.CONFLICT)
            }
            program.changeStatus(status)
        }
        return ProgramResponse.from(
            program,
            applications.countByProgramIdAndStatusNot(programId, ProgramApplicationStatus.CANCELLED),
            attachments.query(programId),
        )
    }
}
