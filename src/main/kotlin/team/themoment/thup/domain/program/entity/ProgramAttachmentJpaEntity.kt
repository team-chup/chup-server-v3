package team.themoment.thup.domain.program.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table

@Entity
@Table(name = "tb_program_attachment")
class ProgramAttachmentJpaEntity(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "program_id", nullable = false)
    val program: ProgramJpaEntity,
    @Column(name = "file_name", nullable = false)
    val fileName: String,
    @Column(name = "storage_key", nullable = false)
    val storageKey: String,
    @Column(name = "file_size", nullable = false)
    val fileSize: Long,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set
}
