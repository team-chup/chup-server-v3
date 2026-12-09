package team.themoment.thup.domain.company.util

import org.springframework.http.HttpStatus
import org.springframework.web.multipart.MultipartFile
import team.themoment.sdk.exception.ExpectedException

/**
 * 로고 파일의 형식을 판별한다.
 * 로고는 브라우저가 바로 표시하므로, 요청이 보낸 Content-Type이나 확장자 대신 파일 앞부분(시그니처)으로 확인한다.
 * 스크립트를 담을 수 있는 SVG는 허용하지 않는다.
 */
object LogoContentTypeResolver {
    private const val HEADER_LENGTH = 12
    private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private val JPEG_SIGNATURE = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
    private val RIFF_SIGNATURE = "RIFF".toByteArray()
    private val WEBP_SIGNATURE = "WEBP".toByteArray()

    fun resolve(file: MultipartFile): String {
        val header = file.inputStream.use { it.readNBytes(HEADER_LENGTH) }
        return when {
            header.hasAt(0, PNG_SIGNATURE) -> "image/png"
            header.hasAt(0, JPEG_SIGNATURE) -> "image/jpeg"
            // WebP는 "RIFF" + 파일 크기 4바이트 + "WEBP"로 시작한다
            header.hasAt(0, RIFF_SIGNATURE) && header.hasAt(8, WEBP_SIGNATURE) -> "image/webp"
            else -> throw ExpectedException("로고는 PNG, JPG, WebP 이미지만 등록할 수 있습니다.", HttpStatus.BAD_REQUEST)
        }
    }

    private fun ByteArray.hasAt(
        offset: Int,
        signature: ByteArray,
    ): Boolean = size >= offset + signature.size && signature.indices.all { this[offset + it] == signature[it] }
}
