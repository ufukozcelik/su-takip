package com.sutakip.app.data

/**
 * Günlük su ihtiyacı için yaygın kullanılan basit bir tahmin:
 *  - Kilo başına: 30 yaş ve altı 35 ml, 31-55 yaş 33 ml, 55 üstü 30 ml
 *  - Orta düzey hareket +350 ml, çok aktif +700 ml
 *  - Sıcak iklim / çok terleme +500 ml
 * Sonuç 50 ml'ye yuvarlanır ve 1500-4500 ml arasında tutulur.
 * Tıbbi tavsiye değildir; böbrek/kalp rahatsızlığı olanlar doktoruna danışmalıdır.
 */
object GoalCalculator {
    fun calculate(weightKg: Int, age: Int, activity: Int, hotClimate: Boolean): Int {
        val perKg = when {
            age <= 30 -> 35
            age <= 55 -> 33
            else -> 30
        }
        var ml = weightKg * perKg
        ml += when (activity) {
            1 -> 350
            2 -> 700
            else -> 0
        }
        if (hotClimate) ml += 500
        ml = ((ml + 25) / 50) * 50
        return ml.coerceIn(1500, 4500)
    }
}
