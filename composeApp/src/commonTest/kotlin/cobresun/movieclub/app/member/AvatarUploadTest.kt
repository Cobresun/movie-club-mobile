package cobresun.movieclub.app.member

import cobresun.movieclub.app.member.data.network.avatarFileName
import kotlin.test.Test
import kotlin.test.assertEquals

class AvatarUploadTest {
    @Test
    fun fileNameMatchesTheEncodedFormat() {
        assertEquals("avatar.webp", avatarFileName("image/webp"))
        assertEquals("avatar.png", avatarFileName("image/png"))
        assertEquals("avatar.heic", avatarFileName("image/heic"))
        assertEquals("avatar.jpg", avatarFileName("image/jpeg"))
    }
}
