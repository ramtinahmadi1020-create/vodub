package com.vodub.app;

/** Persian translations for VoDub controls and messages. */
final class PersianUi {
    private PersianUi() {}

    static String translate(String english) {
        switch (english) {
            case "Back": return "بازگشت";
            case "Settings": return "تنظیمات";
            case "Local videos · Persian subtitles · Offline narration": return "فیلم‌های محلی · زیرنویس فارسی · گویندگی آفلاین";
            case "Open video file": return "باز کردن فایل فیلم";
            case "The system file picker is unavailable.": return "فایل‌گزین گوشی در دسترس نیست.";
            case "Subtitle saved.": return "زیرنویس ذخیره شد.";
            case "Could not save the subtitle.": return "ذخیرهٔ زیرنویس ناموفق بود.";
            case "Checking subtitle file…": return "در حال بررسی فایل زیرنویس…";
            case "Could not open subtitles. Choose a text SRT, ASS/SSA, or WebVTT file.": return "زیرنویس باز نشد. یک فایل متنی SRT، ASS/SSA یا WebVTT انتخاب کنید.";
            case "Video": return "فیلم";
            case "Hide subs": return "پنهان کردن زیرنویس";
            case "Show subs": return "نمایش زیرنویس";
            case "Video options": return "گزینه‌های فیلم";
            case "Preparing video and subtitles…": return "در حال آماده‌سازی فیلم و زیرنویس…";
            case "No supported subtitle track. Import one from the video menu.": return "ترک زیرنویس پشتیبانی‌شده پیدا نشد. از منوی فیلم یک فایل وارد کنید.";
            case "Imported subtitles": return "زیرنویس واردشده";
            case "Embedded subtitles": return "زیرنویس داخلی";
            case "This video could not play. Check its format, codecs, and file access.": return "فیلم پخش نشد. قالب، کدک و دسترسی فایل را بررسی کنید.";
            case "Import subtitle file": return "وارد کردن فایل زیرنویس";
            case "Use embedded subtitles": return "استفاده از زیرنویس داخلی";
            case "Export embedded subtitles as SRT": return "ذخیرهٔ زیرنویس داخلی به صورت SRT";
            case "Extracting embedded subtitles…": return "در حال استخراج زیرنویس داخلی…";
            case "Subtitles extracted. Choose where to save them.": return "زیرنویس استخراج شد. محل ذخیره را انتخاب کنید.";
            case "No extractable text track was found in this MKV.": return "در این فایل MKV ترک متنی قابل استخراج پیدا نشد.";
            case "Playing sample…": return "در حال پخش نمونه…";
            case "Installed and ready offline": return "آمادهٔ استفادهٔ آفلاین";
            case "Language": return "زبان برنامه";
            case "Cancel": return "لغو";
            case "Show subtitle text": return "نمایش متن زیرنویس";
            case "Read Persian subtitles aloud": return "خواندن زیرنویس فارسی";
            case "Narration speed": return "سرعت گوینده";
            case "Narration volume": return "بلندی صدای گوینده";
            case "Movie volume": return "بلندی صدای فیلم";
            case "Movie volume during narration": return "صدای فیلم هنگام گویندگی";
            case "Offline Persian voice": return "گویندهٔ فارسی آفلاین";
            case "Piper Ganji is included. No internet or separate download is needed.": return "صدای Piper Ganji همراه برنامه است و به اینترنت یا دانلود جداگانه نیاز ندارد.";
            case "Play voice sample": return "پخش نمونهٔ صدا";
            case "Generating sample…": return "در حال آماده‌سازی نمونهٔ صدا…";
            case "The model did not generate any audio.": return "مدل هیچ صدایی تولید نکرد.";
            case "Couldn't generate Persian audio. Check your free storage and retry.": return "تولید صدای فارسی ناموفق بود. فضای خالی گوشی را بررسی و دوباره امتحان کنید.";
            case "Couldn't play narration audio.": return "پخش صدای گوینده ناموفق بود.";
            case "Browse TV videos": return "مرور فیلم‌های تلویزیون";
            case "TV videos": return "فیلم‌های تلویزیون";
            case "Use the remote arrows and OK to select. Press Back to return.": return "با جهت‌های کنترل و دکمهٔ تأیید انتخاب کنید. برای برگشت، دکمهٔ بازگشت را بزنید.";
            case "Loading videos…": return "در حال بارگذاری فیلم‌ها…";
            case "No indexed videos found. Try opening the file from a TV file manager.": return "فیلمی در فهرست تلویزیون پیدا نشد. فایل را از مدیر فایل تلویزیون باز کنید.";
            case "TV video access was not granted. You can still open a file from a TV file manager.": return "دسترسی به فیلم‌ها داده نشد. هنوز می‌توانید از مدیر فایل تلویزیون فیلم باز کنید.";
            case "Pause": return "مکث";
            case "Play": return "پخش";
            case "Seek back 10 seconds": return "ده ثانیه عقب";
            case "Seek forward 10 seconds": return "ده ثانیه جلو";
            case "Retry playback": return "تلاش دوباره برای پخش";
            case "Playback stalled or could not decode. Use Retry playback in the video menu.": return "پخش متوقف شد. از منوی فیلم گزینهٔ تلاش دوباره برای پخش را بزنید.";
            default: return english;
        }
    }
}
