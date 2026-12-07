package team.themoment.thup.domain.program.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.web.multipart.MultipartFile
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.job.util.AttachmentFileTypeResolver
import team.themoment.thup.domain.program.dto.ProgramAttachmentResponse
import team.themoment.thup.domain.program.entity.ProgramAttachmentJpaEntity
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.repository.ProgramAttachmentRepository
import team.themoment.thup.global.storage.FileDownload
import team.themoment.thup.global.storage.FileStorageService

@Service
class ProgramAttachments(
    private val repository: ProgramAttachmentRepository,
    private val storage: FileStorageService,
) {
    fun query(programId: Long): List<ProgramAttachmentResponse> =
        repository.findAllByProgramIdOrderByIdAsc(programId).map(ProgramAttachmentResponse::from)

    fun download(
        programId: Long,
        fileId: Long,
    ): FileDownload {
        val attachment =
            repository.findByProgramIdAndId(programId, fileId)
                ?: throw ExpectedException("첨부파일을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
        return FileDownload(storage.loadAsResource(attachment.storageKey), attachment.fileName)
    }

    fun replace(
        program: ProgramJpaEntity,
        removeIds: Set<Long>,
        files: List<MultipartFile>,
    ): List<ProgramAttachmentResponse> {
        val programId = requireNotNull(program.id)
        val existing = repository.findAllByProgramIdOrderByIdAsc(programId)
        val (removed, retained) = existing.partition { it.id in removeIds }
        if (removed.size != removeIds.size) {
            throw ExpectedException("프로그램에 속하지 않은 첨부파일은 삭제할 수 없습니다.", HttpStatus.BAD_REQUEST)
        }
        if (retained.size + files.size > MAX_COUNT) {
            throw ExpectedException("첨부파일은 최대 ${MAX_COUNT}개까지 등록할 수 있습니다.", HttpStatus.BAD_REQUEST)
        }
        if (files.any { it.isEmpty || it.size > MAX_SIZE || (it.originalFilename?.length ?: 0) > 255 }) {
            throw ExpectedException("첨부파일의 크기 또는 이름이 올바르지 않습니다.", HttpStatus.BAD_REQUEST)
        }
        files.forEach { AttachmentFileTypeResolver.resolve(it) }
        remove(removed)
        val added =
            files.map { file ->
                val stored = storage.store(file, "program-attachments/$programId")
                TransactionSynchronizationManager.registerSynchronization(
                    object : TransactionSynchronization {
                        override fun afterCompletion(status: Int) {
                            if (status == TransactionSynchronization.STATUS_ROLLED_BACK) storage.delete(stored.storageKey)
                        }
                    },
                )
                repository.save(ProgramAttachmentJpaEntity(program, stored.originalFileName, stored.storageKey, stored.size))
            }
        return (retained + added).map(ProgramAttachmentResponse::from)
    }

    fun removeAll(programId: Long) {
        remove(repository.findAllByProgramIdOrderByIdAsc(programId))
    }

    private fun remove(attachments: List<ProgramAttachmentJpaEntity>) {
        if (attachments.isEmpty()) return
        repository.deleteAll(attachments)
        TransactionSynchronizationManager.registerSynchronization(
            object : TransactionSynchronization {
                override fun afterCommit() {
                    attachments.forEach { storage.delete(it.storageKey) }
                }
            },
        )
    }

    companion object {
        private const val MAX_COUNT = 5
        private const val MAX_SIZE = 20L * 1024 * 1024
    }
}
