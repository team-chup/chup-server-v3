package team.themoment.thup.domain.program.service

import org.springframework.context.ApplicationEventPublisher
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.ProgramResponse
import team.themoment.thup.domain.program.dto.ProgramWriteRequest
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.domain.program.util.ProgramInputValidator

@Service
class CreateProgramService(
    private val programRepository: ProgramRepository,
    private val attachments: ProgramAttachments,
    private val events: ApplicationEventPublisher,
) {
    @Transactional
    fun execute(
        request: ProgramWriteRequest,
        files: List<MultipartFile> = emptyList(),
    ): ProgramResponse {
        val input = ProgramInputValidator.validate(request.title, request.startAt, request.capacity)
        val selectionType =
            request.selectionType ?: throw ExpectedException("선발 방식을 선택해야 합니다.", HttpStatus.BAD_REQUEST)
        // 유형이 없으면 학생용 목록의 유형 필터 어디에도 나오지 않는다
        if (request.type == null) {
            throw ExpectedException("프로그램 유형을 선택해야 합니다.", HttpStatus.BAD_REQUEST)
        }
        val details = request.details(input.startAt)
        if (request.removeAttachmentIds.isNotEmpty()) {
            throw ExpectedException("등록할 때는 첨부파일을 삭제할 수 없습니다.", HttpStatus.BAD_REQUEST)
        }

        val saved =
            programRepository.save(
                ProgramJpaEntity(
                    title = input.title,
                    startAt = input.startAt,
                    capacity = input.capacity,
                    selectionType = selectionType,
                    details = details,
                ),
            )
        val savedAttachments = if (files.isEmpty()) emptyList() else attachments.replace(saved, emptySet(), files)
        events.publishEvent(ProgramCreated(requireNotNull(saved.id), saved.title, saved.startAt, saved.capacity))
        return ProgramResponse.from(saved, attachments = savedAttachments)
    }
}
