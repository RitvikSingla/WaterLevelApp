package eu.tutorials.waterlevelapp.repository

import eu.tutorials.waterlevelapp.model.User

interface UserRepository {
    suspend fun getAllUsers(): List<User>
    suspend fun updateUser(user: User): Result<Unit>
}