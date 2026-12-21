package com.example.data

import com.google.firebase.firestore.FieldValue

object SalonSeedData {
    fun initialMasters(): List<Pair<String, Map<String, Any>>> = listOf(
        "master_anna" to mapOf(
            "name" to "Анна Соколова",
            "specialty" to ServiceCategory.NAILS.name,
            "roleTitle" to "Топ-мастер маникюра",
            "experienceYears" to 7L,
            "bio" to "Комбинированный маникюр, микрофренч, тонкое укрепление и бережный уход за кутикулой.",
            "initials" to "АС",
            "accentColorHex" to 0xFF6E4224L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        "master_maria" to mapOf(
            "name" to "Мария Волкова",
            "specialty" to ServiceCategory.HAIR.name,
            "roleTitle" to "Стилист-колорист",
            "experienceYears" to 8L,
            "bio" to "Сложные техники окрашивания AirTouch и балаяж, голливудские волны и стрижки.",
            "initials" to "МВ",
            "accentColorHex" to 0xFFA67518L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        "master_elena" to mapOf(
            "name" to "Елена Крылова",
            "specialty" to ServiceCategory.NAILS.name,
            "roleTitle" to "Мастер маникюра и педикюра",
            "experienceYears" to 5L,
            "bio" to "Нюдовые и коралловые покрытия, минималистичный дизайн и смарт-педикюр.",
            "initials" to "ЕК",
            "accentColorHex" to 0xFF8D5E3CL,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        "master_polina" to mapOf(
            "name" to "Полина Орлова",
            "specialty" to ServiceCategory.HAIR.name,
            "roleTitle" to "Парикмахер-универсал",
            "experienceYears" to 6L,
            "bio" to "Женские стрижки, объемные укладки на брашинг и подбор домашнего ухода.",
            "initials" to "ПО",
            "accentColorHex" to 0xFF56321BL,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun initialServices(): List<Pair<String, Map<String, Any>>> = listOf(
        "service_mani_gel" to mapOf(
            "name" to "Комби-маникюр + гель-лак",
            "category" to ServiceCategory.NAILS.name,
            "description" to "Снятие, комбинированный маникюр, выравнивание базой и покрытие в один тон.",
            "priceUah" to 750L,
            "durationMinutes" to 90L,
            "popular" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        "service_french" to mapOf(
            "name" to "Микрофренч или дизайн фольгой",
            "category" to ServiceCategory.NAILS.name,
            "description" to "Коралловый или молочный френч, тонкие линии и акценты фольгой.",
            "priceUah" to 950L,
            "durationMinutes" to 120L,
            "popular" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        "service_japanese" to mapOf(
            "name" to "Японский эко-маникюр",
            "category" to ServiceCategory.NAILS.name,
            "description" to "Уход за ногтевой пластиной минеральной пастой и пудрой до естественного блеска.",
            "priceUah" to 650L,
            "durationMinutes" to 60L,
            "popular" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        "service_pedicure" to mapOf(
            "name" to "Смарт-педикюр с покрытием",
            "category" to ServiceCategory.NAILS.name,
            "description" to "Обработка стоп дисками, аккуратные пальчики и стойкое покрытие гель-лаком.",
            "priceUah" to 1100L,
            "durationMinutes" to 90L,
            "popular" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        "service_haircut" to mapOf(
            "name" to "Женская стрижка и укладка",
            "category" to ServiceCategory.HAIR.name,
            "description" to "Мытье головы, стрижка по выбранной форме и укладка на брашинг.",
            "priceUah" to 850L,
            "durationMinutes" to 60L,
            "popular" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        "service_waves" to mapOf(
            "name" to "Голливудские волны",
            "category" to ServiceCategory.HAIR.name,
            "description" to "Стойкая вечерняя укладка с мягким сиянием.",
            "priceUah" to 1200L,
            "durationMinutes" to 60L,
            "popular" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        "service_color_one" to mapOf(
            "name" to "Окрашивание в один тон",
            "category" to ServiceCategory.HAIR.name,
            "description" to "Окрашивание с уходом для ровного оттенка и блеска волос.",
            "priceUah" to 1900L,
            "durationMinutes" to 120L,
            "popular" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        "service_airtouch" to mapOf(
            "name" to "Сложное окрашивание AirTouch",
            "category" to ServiceCategory.HAIR.name,
            "description" to "Плавный переход оттенка с тонированием и восстановлением волос.",
            "priceUah" to 3800L,
            "durationMinutes" to 180L,
            "popular" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )

    fun initialPortfolio(): List<Pair<String, Map<String, Any>>> = listOf(
        "portfolio_1" to mapOf(
            "masterId" to "master_anna",
            "title" to "Коралловый глянец и золото",
            "category" to ServiceCategory.NAILS.name,
            "imageResKey" to "nails_coral",
            "priceLabel" to "950 ₴",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        "portfolio_2" to mapOf(
            "masterId" to "master_maria",
            "title" to "Карамельные голливудские волны",
            "category" to ServiceCategory.HAIR.name,
            "imageResKey" to "hair_waves",
            "priceLabel" to "1 200 ₴",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        "portfolio_3" to mapOf(
            "masterId" to "master_elena",
            "title" to "Молочный микрофренч с кораллом",
            "category" to ServiceCategory.NAILS.name,
            "imageResKey" to "nails_french",
            "priceLabel" to "950 ₴",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ),
        "portfolio_4" to mapOf(
            "masterId" to "master_polina",
            "title" to "Укладка и объем",
            "category" to ServiceCategory.HAIR.name,
            "imageResKey" to "salon_hero",
            "priceLabel" to "850 ₴",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    )
}
