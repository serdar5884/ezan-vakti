# kuran_fonetik.tsv.gz

Her ayetin beklenen Hafs okunuşu (Kur'an fonetik yazısı), kelime aralıkları ve tecvid birimleri.
quran-transcript 0.6.4 (obadx) ile hesaplandı; birimler Hisnlabs/tajweed-v2 (Apache-2.0) imam.py kurallarına göre çıkarıldı.
Uygulama bu dosyayı "Kur'an'a özel kontrol" modeli indirilirken birlikte indirir.

Satır: sure, ayet, uthmani kelimeler, fonetik, kelime aralıkları (a-b), birimler (s.e.tür.kelime.hedef.kural.harf)

# kuran_model.ort.gz

Hisnlabs/tajweed-v2 (Apache-2.0, https://huggingface.co/Hisnlabs/tajweed-v2, sürüm b3b0503d32b4d9a8a0447880b4564fd3e9d69c15)
`onnx/model-int8.onnx` dosyasının, uygulamadaki küçük ONNX Runtime'ın açabilmesi için ORT biçimine çevrilmiş hâlidir.
Değişiklik: yalnız biçim çevirisi (onnxruntime 1.32.0, `convert_onnx_models_to_ort --optimization_style Fixed
--target_platform arm --enable_type_reduction`) ve gzip. Ağırlıklar ve çıktılar aynıdır.
Açılmış dosya sha256: f4e14af16b4fb9b8a85c07220df074be226a8c02fdec42cbb00e580ebf28eefc
Gereken işlemler listesi: ort/ops.config
