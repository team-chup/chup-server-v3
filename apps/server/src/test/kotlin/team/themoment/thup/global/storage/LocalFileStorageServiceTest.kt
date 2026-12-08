package team.themoment.thup.global.storage

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldEndWith
import org.springframework.mock.web.MockMultipartFile

class LocalFileStorageServiceTest :
    DescribeSpec({
        val baseDir = tempdir()
        val service = LocalFileStorageService(FileStorageProperties(baseDir.path))

        fun store(fileName: String) = service.store(MockMultipartFile("file", fileName, null, byteArrayOf(1)), "logos")

        it("원본 파일의 확장자를 저장 키에 붙인다") {
            val stored = store("logo.png")

            stored.storageKey shouldEndWith ".png"
            baseDir.resolve(stored.storageKey).exists() shouldBe true
        }

        it("확장자가 너무 길면 저장 키에 붙이지 않는다") {
            val stored = store("logo." + "a".repeat(210))

            stored.storageKey.contains('.') shouldBe false
            baseDir.resolve(stored.storageKey).exists() shouldBe true
        }
    })
