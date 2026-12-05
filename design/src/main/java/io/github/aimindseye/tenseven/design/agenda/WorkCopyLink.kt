package io.github.aimindseye.tenseven.design.agenda

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.CrossProfileApps
import android.os.Binder
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * The link from an app's Personal copy to its own copy in the Work profile, over Android's connected work and
 * personal apps. It works only when TenSeven Spaces (the profile owner) lists the app as connected, the app holds
 * INTERACT_ACROSS_PROFILES, and the owner has allowed it once (Settings > Connected work & personal apps, or
 * [askIntent]). Otherwise [fetch] finds nothing. The Work copy answers only its own app (same app id).
 */
class WorkCopyLink(
    context: Context,
    private val service: Class<out WorkAgendaService>,
) {
    private val app = context.applicationContext
    private val crossProfile = app.getSystemService(CrossProfileApps::class.java)

    /** True in the Personal profile, where the Work copy's rows are merged in. */
    fun isPersonal(): Boolean = app.getSystemService(UserManager::class.java)?.isManagedProfile != true

    /** The Work profile, when this app also has a copy there. */
    fun workProfile(): UserHandle? = if (isPersonal()) crossProfile?.targetUserProfiles?.firstOrNull() else null

    /** The owner allowed the connection. */
    fun connected(): Boolean = runCatching { crossProfile?.canInteractAcrossProfiles() == true }.getOrDefault(false)

    /** The connection may be asked for (Spaces lists this app and both copies are installed). */
    fun canAsk(): Boolean = runCatching { crossProfile?.canRequestInteractAcrossProfiles() == true }.getOrDefault(false)

    /** Android's screen where the owner allows the connection. Only when [canAsk]. */
    fun askIntent(): Intent? = runCatching { crossProfile?.createRequestInteractAcrossProfilesIntent() }.getOrNull()

    /** The Work copy's rows in [window]; empty when not connected, on the main thread, or after [TIMEOUT_MS]. */
    fun fetch(window: AgendaWindow): List<AgendaRow> {
        val profile = workProfile()
        if (profile == null || !connected() || Looper.myLooper() == Looper.getMainLooper()) return emptyList()
        val ready = LinkedBlockingQueue<IBinder>(1)
        val connection =
            object : ServiceConnection {
                override fun onServiceConnected(
                    name: ComponentName?,
                    binder: IBinder?,
                ) {
                    binder?.let(ready::offer)
                }

                override fun onServiceDisconnected(name: ComponentName?) = Unit
            }
        val intent = Intent().setClassName(app.packageName, service.name)
        return try {
            val bound = app.bindServiceAsUser(intent, connection, Context.BIND_AUTO_CREATE, profile)
            val binder = if (bound) ready.poll(TIMEOUT_MS, TimeUnit.MILLISECONDS) else null
            binder?.let { call(it, window) }.orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: android.os.RemoteException) {
            emptyList()
        } finally {
            runCatching { app.unbindService(connection) }
        }
    }

    private fun call(
        binder: IBinder,
        window: AgendaWindow,
    ): List<AgendaRow> {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(DESCRIPTOR)
            data.writeLong(window.from)
            data.writeLong(window.to)
            if (binder.transact(FETCH, data, reply, 0)) AgendaRows.read(reply, work = true) else emptyList()
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    companion object {
        const val TIMEOUT_MS = 3_000L
        internal const val FETCH = IBinder.FIRST_CALL_TRANSACTION
        internal const val DESCRIPTOR = "io.github.aimindseye.tenseven.design.agenda.WorkCopy"
    }
}

/**
 * The Work copy's side of [WorkCopyLink]: a service that is not exported, so only this same app can bind it, here
 * or from its Personal copy. It answers only callers with this app's id, and only with [rows] in the window asked.
 */
abstract class WorkAgendaService : Service() {
    /** This copy's own rows in [window]. Runs on a binder thread. */
    abstract fun rows(window: AgendaWindow): List<AgendaRow>

    private val binder =
        object : Binder() {
            override fun onTransact(
                code: Int,
                data: Parcel,
                reply: Parcel?,
                flags: Int,
            ): Boolean {
                if (code != WorkCopyLink.FETCH) return super.onTransact(code, data, reply, flags)
                if (appId(getCallingUid()) != appId(Process.myUid())) {
                    throw SecurityException("Only this app's own copy may ask")
                }
                data.enforceInterface(WorkCopyLink.DESCRIPTOR)
                val window = AgendaWindow.of(data.readLong(), data.readLong())
                val rows = window?.let { w -> rows(w).filter(w::holds) }.orEmpty()
                reply?.let { AgendaRows.write(it, rows) }
                return true
            }
        }

    override fun onBind(intent: Intent?): IBinder = binder

    private companion object {
        /** Android gives each user a range of 100 000 uids; an app has the same id in every profile. */
        const val UIDS_PER_USER = 100_000

        fun appId(uid: Int): Int = uid % UIDS_PER_USER
    }
}
