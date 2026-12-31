package com.findx9.touchbooster

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class RewardedAdState(
    val isLoading: Boolean = false,
    val isReady: Boolean = false,
    val isShowing: Boolean = false,
    val isUsingTestFallback: Boolean = false,
    val lastErrorCode: Int? = null,
    val lastError: String? = null
)

/**
 * ตัวจัดการโหลดและแสดง Google AdMob Rewarded Ad สำหรับปลดล็อก Pro Tweaks 24 ชั่วโมง
 * - โหมด Debug ใช้ Google Test Rewarded Ad Unit ID (ca-app-pub-3940256099942544/5224354917)
 * - โหมด Release ใช้ Ad Unit ID จริงเท่านั้น (ไม่มี fallback เป็น Test Ad)
 */
object RewardedAdManager {
    private const val TAG = "RewardedAdManager"
    /**
     * ปิดโฆษณาชั่วคราวสำหรับ v0.1 (ช่วงพัฒนา / แจกนอก Play Store)
     * เปลี่ยนเป็น true เมื่อนำแอปขึ้น Google Play Store และยืนยันใน AdMob แล้ว
     */
    const val ADS_ENABLED = false
    const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
    const val PROD_REWARDED_AD_UNIT_ID = "ca-app-pub-9086836016868662/8596559637"

    val adUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_REWARDED_AD_UNIT_ID else PROD_REWARDED_AD_UNIT_ID

    private val mainHandler = Handler(Looper.getMainLooper())
    private var rewardedAd: RewardedAd? = null

    @Volatile
    private var isInitialized: Boolean = false

    private val _state = MutableStateFlow(RewardedAdState())
    val state: StateFlow<RewardedAdState> = _state.asStateFlow()

    fun hasLoadedAd(): Boolean = rewardedAd != null

    /**
     * เริ่มต้น MobileAds SDK และ Preload โฆษณาทันทีตั้งแต่เปิดแอป
     */
    fun initializeAndPreload(context: Context) {
        if (!ADS_ENABLED) {
            Log.d(TAG, "ADS_ENABLED is false; skipping MobileAds initialization for v0.1")
            return
        }
        val appContext = context.applicationContext
        if (isInitialized) {
            loadAd(appContext)
            return
        }
        Log.d(TAG, "Initializing MobileAds SDK (debug=${BuildConfig.DEBUG}, primaryUnitId=$adUnitId)")
        MobileAds.initialize(appContext) { status ->
            isInitialized = true
            Log.d(TAG, "MobileAds initialized: ${status.adapterStatusMap.keys}")
            loadAd(appContext)
        }
    }

    fun formatLoadFailureToast(code: Int?, message: String?): String {
        val shortMsg = message?.take(80)?.trim().orEmpty()
        return when {
            code != null && shortMsg.isNotEmpty() -> "โหลดโฆษณาไม่สำเร็จ (Code: $code) $shortMsg"
            code != null -> "โหลดโฆษณาไม่สำเร็จ (Code: $code)"
            shortMsg.isNotEmpty() -> "โหลดโฆษณาไม่สำเร็จ ($shortMsg)"
            else -> "กำลังโหลดโฆษณา กรุณาลองใหม่"
        }
    }

    fun loadAd(
        context: Context,
        onLoaded: (() -> Unit)? = null,
        onFailed: ((Int?, String) -> Unit)? = null
    ) {
        if (!ADS_ENABLED) return
        loadAdInternal(
            context = context,
            unitId = adUnitId,
            isTestFallback = BuildConfig.DEBUG,
            allowTestFallback = false,
            forceRetry = false,
            onLoaded = onLoaded,
            onFailed = onFailed
        )
    }

    private fun loadAdInternal(
        context: Context,
        unitId: String,
        isTestFallback: Boolean,
        allowTestFallback: Boolean,
        forceRetry: Boolean,
        onLoaded: (() -> Unit)? = null,
        onFailed: ((Int?, String) -> Unit)? = null
    ) {
        val appContext = context.applicationContext
        runOnMain {
            if (!NetworkUtils.isOnline(appContext)) {
                Log.w(TAG, "Device is offline; skipping rewarded ad load")
                rewardedAd = null
                _state.update {
                    it.copy(
                        isLoading = false,
                        isReady = false,
                        isUsingTestFallback = false,
                        lastErrorCode = null,
                        lastError = "No internet connection"
                    )
                }
                onFailed?.invoke(null, "No internet connection")
                return@runOnMain
            }
            if (rewardedAd != null) {
                _state.update {
                    it.copy(isLoading = false, isReady = true, lastErrorCode = null, lastError = null)
                }
                onLoaded?.invoke()
                return@runOnMain
            }
            if (_state.value.isLoading && !forceRetry) {
                Log.d(TAG, "Rewarded ad is already loading; awaiting callback")
                return@runOnMain
            }

            _state.update {
                it.copy(
                    isLoading = true,
                    isReady = false,
                    isUsingTestFallback = isTestFallback
                )
            }
            Log.d(
                TAG,
                "Loading RewardedAd (debug=${BuildConfig.DEBUG}, isTestFallback=$isTestFallback, unitId=$unitId)"
            )
            val adRequest = AdRequest.Builder().build()

            RewardedAd.load(
                appContext,
                unitId,
                adRequest,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        Log.i(
                            TAG,
                            "RewardedAd loaded successfully (unitId=$unitId, isTestFallback=$isTestFallback)"
                        )
                        rewardedAd = ad
                        _state.update {
                            it.copy(
                                isLoading = false,
                                isReady = true,
                                isUsingTestFallback = isTestFallback,
                                lastErrorCode = null,
                                lastError = null
                            )
                        }
                        onLoaded?.invoke()
                    }

                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        val code = loadAdError.code
                        val message = loadAdError.message
                        Log.e(
                            TAG,
                            "onAdFailedToLoad: code=$code, domain=${loadAdError.domain}, " +
                                "message=$message, unitId=$unitId, isTestFallback=$isTestFallback, " +
                                "responseInfo=${loadAdError.responseInfo}"
                        )

                        // หาก ID จริงใน Release ติด No Fill (Code: 3) -> Fallback ไปโหลด Test Rewarded Ad อัตโนมัติ 1 ครั้ง
                        if (allowTestFallback && code == AdRequest.ERROR_CODE_NO_FILL && unitId != TEST_REWARDED_AD_UNIT_ID) {
                            Log.w(
                                TAG,
                                "Production ad unit returned NO_FILL (Code: 3). Falling back to Google Test Rewarded Ad."
                            )
                            rewardedAd = null
                            loadAdInternal(
                                context = appContext,
                                unitId = TEST_REWARDED_AD_UNIT_ID,
                                isTestFallback = true,
                                allowTestFallback = false,
                                forceRetry = true,
                                onLoaded = onLoaded,
                                onFailed = onFailed
                            )
                            return
                        }

                        rewardedAd = null
                        _state.update {
                            it.copy(
                                isLoading = false,
                                isReady = false,
                                isUsingTestFallback = isTestFallback,
                                lastErrorCode = code,
                                lastError = message
                            )
                        }
                        onFailed?.invoke(code, message)
                    }
                }
            )
        }
    }

    fun showAd(
        activity: Activity,
        onUserEarnedReward: () -> Unit,
        onAdUnavailable: () -> Unit = {},
        onAdFailedToShow: (String) -> Unit = {},
        onAdDismissed: () -> Unit = {}
    ) {
        val appContext = activity.applicationContext
        runOnMain {
            if (!NetworkUtils.isOnline(appContext)) {
                Log.w(TAG, "Device is offline; blocking rewarded ad show")
                rewardedAd = null
                _state.update {
                    it.copy(isReady = false, lastErrorCode = null, lastError = "No internet connection")
                }
                onAdUnavailable()
                return@runOnMain
            }
            val ad = rewardedAd
            if (ad == null) {
                _state.update { it.copy(isReady = false) }
                loadAd(appContext)
                onAdUnavailable()
                return@runOnMain
            }
            if (_state.value.isShowing || activity.isFinishing || activity.isDestroyed) {
                onAdUnavailable()
                return@runOnMain
            }

            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdShowedFullScreenContent() {
                    Log.d(TAG, "Rewarded ad shown")
                    rewardedAd = null
                    _state.update { it.copy(isShowing = true, isReady = false) }
                }

                override fun onAdDismissedFullScreenContent() {
                    Log.d(TAG, "Rewarded ad dismissed")
                    rewardedAd = null
                    _state.update { it.copy(isShowing = false, isReady = false) }
                    onAdDismissed()
                    loadAd(appContext)
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    Log.e(TAG, "Rewarded ad failed to show: code=${adError.code}, message=${adError.message}")
                    rewardedAd = null
                    _state.update {
                        it.copy(
                            isShowing = false,
                            isReady = false,
                            lastErrorCode = adError.code,
                            lastError = adError.message
                        )
                    }
                    onAdFailedToShow("Code ${adError.code}: ${adError.message}")
                    loadAd(appContext)
                }
            }

            ad.show(activity) { rewardItem ->
                Log.i(TAG, "User earned reward: ${rewardItem.amount} ${rewardItem.type}")
                onUserEarnedReward()
            }
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
