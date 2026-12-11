package com.mynasmah.mykamus.data.recovery

import android.annotation.SuppressLint
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.util.Log
import java.io.File
import java.io.FileDescriptor
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.security.MessageDigest
import java.util.UUID

/** Why a write or a rename failed, read from the errno the system reported (never from the text of a message). */
enum class FailureCause { STORAGE_FULL, PERMISSION, READ_ONLY, IO, UNKNOWN }

/** A failed write or rename, with the errno the system gave (null when there was none, for example a failing source). */
class ReplaceFailure(val reason: FailureCause, val errno: Int?, message: String, cause: Throwable? = null) : IOException(message, cause)

/** What [FileReplacer.writeTemp] wrote: the new temporary [temp] file, its number of [bytes] and their SHA-256 (lowercase hex). */
class CopyResult(val temp: File, val bytes: Long, val sha256: String)

/**
 * The file operations of replacing the dictionary (docs/architecture/SPRINT_4_PLAN.md, 6.1.5). The temporary file is
 * written in the directory of the target and replaces it with a rename, so the replacement is atomic: a reader sees the
 * old file or the new one, never a mix. A failure reports its reason from the errno, on every Android version.
 */
interface FileReplacer {

    /**
     * Copies [source] into a **new** temporary file in the directory of [target], computing its SHA-256 on the way, and
     * syncs it to disk. The file is created exclusively with a name nobody has used, so an old leftover is never reused.
     * Any failure closes the file, deletes it and throws [ReplaceFailure]; the target and its sidecar files are not touched.
     */
    fun writeTemp(source: InputStream, target: File, onProgress: (bytesWritten: Long) -> Unit = {}): CopyResult

    /** Renames [temp] over [target] in one step. They must be in the same directory (the same file system). */
    fun replace(temp: File, target: File)

    /** Syncs the directory entry of a rename to disk. Best effort: returns false (and logs) when it could not. */
    fun syncDirectory(directory: File): Boolean

    /** Deletes [file] if it exists; never throws. */
    fun deleteQuietly(file: File)
}

/**
 * The system calls [OsFileReplacer] makes. They sit behind this interface only so that a test can make a write return
 * fewer bytes than asked, or fail with a given errno: neither can be provoked on a real file system.
 */
internal interface OsOps {
    @Throws(ErrnoException::class)
    fun open(path: String, flags: Int, mode: Int): FileDescriptor

    @Throws(ErrnoException::class, InterruptedIOException::class)
    fun write(fd: FileDescriptor, buffer: ByteArray, offset: Int, count: Int): Int

    @Throws(ErrnoException::class)
    fun fsync(fd: FileDescriptor)

    @Throws(ErrnoException::class)
    fun close(fd: FileDescriptor)

    @Throws(ErrnoException::class)
    fun rename(from: String, to: String)
}

/** The real system calls, from `android.system.Os` (API 21 and later; the app's minimum is 24). */
internal object RealOs : OsOps {
    override fun open(path: String, flags: Int, mode: Int): FileDescriptor = Os.open(path, flags, mode)
    override fun write(fd: FileDescriptor, buffer: ByteArray, offset: Int, count: Int): Int = Os.write(fd, buffer, offset, count)
    override fun fsync(fd: FileDescriptor) = Os.fsync(fd)
    override fun close(fd: FileDescriptor) = Os.close(fd)
    override fun rename(from: String, to: String) = Os.rename(from, to)
}

/** [FileReplacer] on `android.system.Os`: `open`, `write`, `fsync`, `close` and `rename`, each reporting its own errno. */
class OsFileReplacer internal constructor(private val os: OsOps) : FileReplacer {

    constructor() : this(RealOs)

    override fun writeTemp(source: InputStream, target: File, onProgress: (bytesWritten: Long) -> Unit): CopyResult {

        val directory = target.absoluteFile.parentFile ?: throw IllegalArgumentException("The target has no directory: ${target.path}")

        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L

        val created = try {
            createTemp(directory, target.name)
        } catch (e: ErrnoException) {
            throw asFailure(e)
        }
        val temp = created.first
        val fd = created.second

        var closed = false
        var succeeded = false

        try {
            val buffer = ByteArray(BUFFER_BYTES)

            while (true) {
                val read = try {
                    source.read(buffer)
                } catch (e: IOException) {
                    throw ReplaceFailure(FailureCause.IO, null, "Reading the source failed: ${e.javaClass.simpleName}", e)
                }
                if (read < 0) break

                writeFully(fd, buffer, read)
                digest.update(buffer, 0, read)
                total += read
                onProgress(total)
            }

            os.fsync(fd)
            os.close(fd)
            closed = true
            succeeded = true

        } catch (e: ErrnoException) {
            throw asFailure(e)
        } catch (e: InterruptedIOException) {
            throw ReplaceFailure(FailureCause.IO, null, "The write was interrupted", e)
        } finally {
            if (!closed) closeQuietly(fd)
            if (!succeeded) deleteQuietly(temp)
        }

        return CopyResult(temp, total, digest.digest().joinToString("") { "%02x".format(it) })
    }

    /** A new file, created exclusively (`O_EXCL`), in [directory]. A name that is taken is never reused: another is tried. */
    // OsConstants.O_CLOEXEC exists in the platform from API 27, but it is a compile-time constant: the compiler writes its
    // value (the Linux one, which every Android kernel accepts) into this code, so it also works on API 24 and later (checked by
    // the on-device tests of the file replacement on API 24 and API 36). Only lint, which looks at the field, objects.
    @SuppressLint("NewApi")
    private fun createTemp(directory: File, base: String): Pair<File, FileDescriptor> {

        var attempts = 0

        while (true) {
            val temp = File(directory, "$base.${UUID.randomUUID().toString().substring(0, NAME_CHARS)}.tmp")
            try {
                val fd = os.open(temp.path, OsConstants.O_WRONLY or OsConstants.O_CREAT or OsConstants.O_EXCL or OsConstants.O_CLOEXEC, MODE_OWNER_ONLY)
                return Pair(temp, fd)
            } catch (e: ErrnoException) {
                if (e.errno == OsConstants.EEXIST && ++attempts < MAX_NAME_ATTEMPTS) continue
                throw e
            }
        }
    }

    /** Writes all of the first [count] bytes of [buffer]: a write may take fewer bytes than asked, and may be interrupted. */
    private fun writeFully(fd: FileDescriptor, buffer: ByteArray, count: Int) {

        var offset = 0
        var interruptions = 0
        var emptyWrites = 0

        while (offset < count) {

            val written = try {
                os.write(fd, buffer, offset, count - offset)
            } catch (e: ErrnoException) {
                if (e.errno == OsConstants.EINTR && ++interruptions <= MAX_RETRIES) continue
                throw e
            }

            if (written <= 0) {
                if (++emptyWrites > MAX_RETRIES) throw ReplaceFailure(FailureCause.IO, null, "A write returned $written bytes $emptyWrites times in a row")
                continue
            }

            emptyWrites = 0
            offset += written
        }
    }

    override fun replace(temp: File, target: File) {

        require(temp.absoluteFile.parentFile?.canonicalFile == target.absoluteFile.parentFile?.canonicalFile) {
            "The temporary file must be in the directory of the target (the same file system), or the rename is not atomic"
        }

        try {
            os.rename(temp.path, target.path)
        } catch (e: ErrnoException) {
            throw asFailure(e)
        }
    }

    override fun syncDirectory(directory: File): Boolean {
        return try {
            val fd = os.open(directory.path, OsConstants.O_RDONLY, 0)
            try {
                os.fsync(fd)
            } finally {
                closeQuietly(fd)
            }
            true
        } catch (e: ErrnoException) {
            Log.w(TAG, "Could not sync the directory ${directory.path}: ${errnoName(e.errno)}")
            false
        }
    }

    override fun deleteQuietly(file: File) {
        try {
            file.delete()
        } catch (ignored: SecurityException) {
        }
    }

    private fun closeQuietly(fd: FileDescriptor) {
        try {
            os.close(fd)
        } catch (ignored: ErrnoException) {
        }
    }

    private fun asFailure(e: ErrnoException): ReplaceFailure =
            ReplaceFailure(causeOf(e.errno), e.errno, "${errnoName(e.errno)}: ${e.message}", e)

    private companion object {
        const val TAG = "FileReplacer"
        const val BUFFER_BYTES = 64 * 1024
        const val NAME_CHARS = 8
        const val MAX_NAME_ATTEMPTS = 5
        const val MAX_RETRIES = 10
        const val MODE_OWNER_ONLY = 384   // 0600

        fun causeOf(errno: Int): FailureCause = when (errno) {
            OsConstants.ENOSPC, OsConstants.EDQUOT -> FailureCause.STORAGE_FULL
            OsConstants.EACCES, OsConstants.EPERM -> FailureCause.PERMISSION
            OsConstants.EROFS -> FailureCause.READ_ONLY
            OsConstants.EIO -> FailureCause.IO
            else -> FailureCause.UNKNOWN
        }

        fun errnoName(errno: Int): String = when (errno) {
            OsConstants.ENOENT -> "ENOENT"
            OsConstants.EACCES -> "EACCES"
            OsConstants.EPERM -> "EPERM"
            OsConstants.EROFS -> "EROFS"
            OsConstants.ENOSPC -> "ENOSPC"
            OsConstants.EDQUOT -> "EDQUOT"
            OsConstants.EIO -> "EIO"
            OsConstants.EXDEV -> "EXDEV"
            OsConstants.EEXIST -> "EEXIST"
            OsConstants.EINTR -> "EINTR"
            else -> "errno $errno"
        }
    }
}
