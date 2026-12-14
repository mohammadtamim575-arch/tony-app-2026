package com.example.call

import android.Manifest
import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.data.model.RealCallPhase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object CallAssistantBus {
    private val _screenedNumber = MutableStateFlow("")
    val screenedNumber: StateFlow<String> = _screenedNumber.asStateFlow()

    fun updateIncomingNumber(number: String) {
        if (number.isNotBlank()) {
            _screenedNumber.value = number.trim()
        }
    }

    fun clearIncomingNumber() {
        _screenedNumber.value = ""
    }
}

class CallAssistantManager(private val context: Context) {

    interface Listener {
        fun onCallPhaseChanged(phase: RealCallPhase, incomingNumber: String)
    }

    private var listener: Listener? = null
    private var telephonyCallback: Any? = null
    @Suppress("DEPRECATION")
    private var legacyPhoneStateListener: PhoneStateListener? = null
    private var isRegistered = false
    private var lastKnownNumber = ""

    fun hasPhoneStatePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED

    fun hasAnswerCallsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) ==
            PackageManager.PERMISSION_GRANTED

    fun isCallScreeningRoleSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    fun isCallScreeningRoleHeld(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            val rm = context.getSystemService(RoleManager::class.java)
            rm?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true &&
                rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        }.getOrDefault(false)
    }

    fun createCallScreeningRoleIntent(): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
            } else {
                null
            }
        }.getOrNull()
    }

    @SuppressLint("MissingPermission")
    fun register(listener: Listener) {
        this.listener = listener
        if (isRegistered || !hasPhoneStatePermission()) return
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    val number = CallAssistantBus.screenedNumber.value.ifBlank { lastKnownNumber }
                    emitState(state, number)
                }
            }
            runCatching {
                tm.registerTelephonyCallback(context.mainExecutor, cb)
                telephonyCallback = cb
                isRegistered = true
            }
        } else {
            @Suppress("DEPRECATION")
            val legacy = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    val number = phoneNumber?.takeIf { it.isNotBlank() }
                        ?: CallAssistantBus.screenedNumber.value.ifBlank { lastKnownNumber }
                    emitState(state, number)
                }
            }
            @Suppress("DEPRECATION")
            runCatching {
                tm.listen(legacy, PhoneStateListener.LISTEN_CALL_STATE)
                legacyPhoneStateListener = legacy
                isRegistered = true
            }
        }
    }

    private fun emitState(state: Int, number: String) {
        if (number.isNotBlank()) lastKnownNumber = number
        val phase = when (state) {
            TelephonyManager.CALL_STATE_RINGING -> RealCallPhase.RINGING
            TelephonyManager.CALL_STATE_OFFHOOK -> RealCallPhase.OFFHOOK
            else -> {
                lastKnownNumber = ""
                CallAssistantBus.clearIncomingNumber()
                RealCallPhase.IDLE
            }
        }
        listener?.onCallPhaseChanged(phase, if (phase == RealCallPhase.IDLE) "" else lastKnownNumber)
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun acceptIncomingCall(): Boolean {
        if (!hasAnswerCallsPermission()) return false
        return runCatching {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager ?: return false
            telecom.acceptRingingCall()
            true
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun endIncomingOrActiveCall(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasAnswerCallsPermission()) return false
        return runCatching {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager ?: return false
            telecom.endCall()
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    fun setSpeakerphone(enable: Boolean) {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (enable) {
                    val speaker = am.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    if (speaker != null) {
                        am.setCommunicationDevice(speaker)
                    } else {
                        am.isSpeakerphoneOn = true
                    }
                } else {
                    am.clearCommunicationDevice()
                    am.isSpeakerphoneOn = false
                }
            } else {
                am.isSpeakerphoneOn = enable
            }
        }
    }

    fun unregister() {
        if (!isRegistered) return
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (telephonyCallback as? TelephonyCallback)?.let { tm.unregisterTelephonyCallback(it) }
                telephonyCallback = null
            } else {
                @Suppress("DEPRECATION")
                legacyPhoneStateListener?.let { tm.listen(it, PhoneStateListener.LISTEN_NONE) }
                legacyPhoneStateListener = null
            }
        }
        isRegistered = false
    }
}
