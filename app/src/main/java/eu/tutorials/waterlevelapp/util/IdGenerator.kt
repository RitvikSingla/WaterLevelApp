
package eu.tutorials.waterlevelapp.util

import eu.tutorials.waterlevelapp.model.UserRole
import java.util.UUID

object IdGenerator {
    fun generate(role: UserRole): String {
        val prefix = when (role) {
            UserRole.ADMIN -> "ADM"
            UserRole.FIELD_PERSONNEL -> "EMP"
            UserRole.SUPERVISOR -> "SUP"
            else -> "USR"
        }
        return "$prefix-${UUID.randomUUID().toString().substring(0, 8).uppercase()}"
    }
}
