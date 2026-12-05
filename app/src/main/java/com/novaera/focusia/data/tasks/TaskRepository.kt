package com.novaera.focusia.data.tasks

import com.novaera.focusia.BuildConfig
import com.novaera.focusia.data.chat.parseUtc
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import java.time.Instant

data class TaskItem(
    val id: Long,
    val title: String,
    val description: String?,
    val done: Boolean,
    val important: Boolean,
    val createdAt: Instant?,
    val orderId: Int,
)

/** Every way a task request can fail, mapped from the HTTP status / exception. */
enum class TaskError {
    /** 404: the task no longer exists. */
    NotFound,
    /** 422: validation failed (empty or too long title/description). */
    Invalid,
    /** 5xx and other server errors. */
    Server,
    /** No connection, connection refused or timeout. */
    Network,
}

class TaskException(val error: TaskError, val detail: String?, cause: Throwable?) :
    Exception(detail ?: error.name, cause)

/** The backend is the source of truth: no local cache. All methods throw [TaskException]. */
class TaskRepository(private val api: TaskApi) {

    /** All tasks matching the filters, in `order_id` order (pages through the API limit). */
    suspend fun list(done: Boolean? = null, important: Boolean? = null): List<TaskItem> = call {
        val all = mutableListOf<TaskItem>()
        while (true) {
            val page = api.list(important = important, done = done, offset = all.size, limit = TaskApi.MAX_LIMIT)
            all += page.map { it.toModel() }
            if (page.size < TaskApi.MAX_LIMIT) break
        }
        all
    }

    suspend fun get(id: Long): TaskItem = call { api.get(id).toModel() }

    suspend fun create(title: String, description: String?, important: Boolean): TaskItem = call {
        api.create(TaskCreateRequest(title = title, description = description, important = important)).toModel()
    }

    suspend fun update(id: Long, request: TaskUpdateRequest): TaskItem = call { api.update(id, request).toModel() }

    suspend fun setDone(id: Long, done: Boolean) = update(id, TaskUpdateRequest(done = done))

    suspend fun setImportant(id: Long, important: Boolean) = update(id, TaskUpdateRequest(important = important))

    /** Moves the task to 1-based position [orderId]; the server shifts the others. */
    suspend fun move(id: Long, orderId: Int) = update(id, TaskUpdateRequest(orderId = orderId))

    suspend fun delete(id: Long) = call {
        val response = api.delete(id)
        if (!response.isSuccessful) throw HttpException(response)
    }

    private suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        val detail = runCatching {
            e.response()?.errorBody()?.string()?.let { TaskApi.json.decodeFromString<TaskErrorDto>(it).detail }
        }.getOrNull()
        val error = when (e.code()) {
            404 -> TaskError.NotFound
            422 -> TaskError.Invalid
            else -> TaskError.Server
        }
        throw TaskException(error, detail, e)
    } catch (e: IOException) {
        throw TaskException(TaskError.Network, e.message, e)
    } catch (e: Exception) {
        // Malformed JSON etc.: treat as a server problem.
        throw TaskException(TaskError.Server, e.message, e)
    }

    companion object {
        /** App-wide instance (the app has no DI framework yet). */
        val default: TaskRepository by lazy { TaskRepository(TaskApi.create(BuildConfig.API_BASE_URL)) }
    }
}

private fun TaskDto.toModel() = TaskItem(
    id = id,
    title = title,
    description = description?.takeIf { it.isNotBlank() },
    done = done,
    important = important,
    createdAt = parseUtc(createdAt),
    orderId = orderId,
)
