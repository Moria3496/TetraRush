# TetraRush – GitHub üzerinden ücretsiz deneme APK'sı oluşturma

Bu projeye `.github/workflows/build-apk.yml` iş akışı eklendi. GitHub'a yüklendiğinde `main` dalına her gönderimde veya Actions sekmesinden elle başlatıldığında Android **debug APK** oluşturmaya çalışır.

## Telefonda GitHub ile kullanma

1. GitHub'da yeni bir repository oluştur. İlk deneme için **Private** seçmek daha güvenlidir.
2. ZIP'in içindeki proje dosyalarını (ZIP dosyasının kendisini değil) repository'nin ana dizinine yükle. `.github/workflows/build-apk.yml` yolu aynen korunmalı.
3. Yükleme tamamlanınca repository'de **Actions** sekmesini aç.
4. **Build TetraRush APK** iş akışını seç. Gerekirse **Run workflow** düğmesine bas.
5. İşlem tamamlanırsa çalışmanın sayfasındaki **Artifacts** bölümünden `TetraRush-debug-apk` dosyasını indir.
6. İndirilen ZIP'i telefonda aç; içindeki `.apk` dosyasını kur.

## Önemli notlar

- Bu bir **debug/test APK'sıdır**; Google Play'e yüklenmeye uygun imzalı release paketi değildir.
- İş akışı, projenin `debugConfig` ayarında beklediği `debug.keystore` dosyasını yalnızca bu derleme için geçici olarak üretir.
- Bu geçici anahtarı kalıcı saklama veya ilerideki sürümlerde aynı uygulamayı güncellemek için kullanma. Yayın için ayrı, güvenli bir upload/release anahtarı gerekir.
- İlk derleme başarısız olursa GitHub Actions günlüklerindeki hata mesajı gerekir; workflow tek başına projenin derleneceğini garanti etmez.
- `app/google-services.json` Firebase proje yapılandırması içeriyor. GitHub repository'sini herkese açık yapmadan önce Firebase güvenlik kurallarını ve yetkili alan adlarını gözden geçir. Bu dosya tek başına servis erişim yetkisi değildir; güvenlik Firestore kuralları ve Firebase ayarlarıyla sağlanır.
- Projede Firebase Authentication/Firestore bağımlılıkları var. APK kurulsa bile Firebase tarafında gerekli yapılandırma veya erişim izinleri yoksa çevrimiçi özellikler çalışmayabilir.
