# Rhythm — נגן מוזיקה אופליין

בסיס Android חדש ב-Kotlin ו-Jetpack Compose, עברית RTL, סריקת MediaStore ותשתית Media3 MediaSessionService.

## בנייה
JDK 17, Android SDK 35, Gradle 8.9; מתוך תיקיית Rhythm להריץ `gradle assembleDebug`.

## מצב אמיתי
זהו שלב בסיסי ולא מוצר מלא: ממשק ראשוני, סריקת קובצי שמע, שירות MediaSession ו-parser ל-LRC. עדיין חסרים חיבור פקדי הניגון, Room, ניהול ספרייה מלא, פלייליסטים, חיפוש, EQ, מנועי Sherpa/Whisper, תור תמלול, עריכת וייצוא LRC ובדיקות על מכשיר. אין לייחס לו יכולות שטרם מומשו.

אין הרשאת INTERNET במניפסט.
