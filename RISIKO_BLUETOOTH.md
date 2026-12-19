# Risiko: TWS (HFP/SCO) bentrok dengan RFCOMM antar HP

## Kenapa bisa bentrok
Tiap HP memegang dua link Bluetooth Classic sekaligus: ACL/RFCOMM ke HP lawan, dan SCO/eSCO (HFP) ke TWS.
SCO memakai slot waktu yang dipesan tetap dan diutamakan. RFCOMM hanya dapat sisa slot. Satu radio membagi waktu.
Bitrate Opus kecil (~3 KB/s), jadi masalahnya bukan lebar pita, tapi **jitter**: paket RFCOMM menunggu slot, atau
diulang karena gangguan. Gejala: suara patah, latensi naik berkala, paket hilang bergelombang.

Risiko lain:
1. Wi-Fi 2.4 GHz dan Bluetooth berbagi radio di banyak HP -> gangguan saat hotspot/Wi-Fi aktif.
2. Saat SCO aktif, A2DP mati. TWS turun ke kualitas telepon (CVSD 8 kHz atau mSBC 16 kHz). Mic juga ikut kualitas ini.
3. Delay internal TWS (buffer di earbud) tidak terlihat oleh app. Total terasa lebih besar dari angka Diagnostik.
4. Sebagian HP hanya izinkan satu SCO. Head unit mobil yang juga terhubung bisa merebut jalur HFP.
5. Merek TWS tertentu menolak HFP jika sedang tersambung ke perangkat kedua (multipoint).
6. Android 12+: `setCommunicationDevice` gagal jika TWS belum tampil di `availableCommunicationDevices`. App tampil peringatan merah.

## Cara ukur lewat layar Diagnostik
Lakukan 3 tes, masing-masing 5 menit, jarak HP sama, lalu "Salin Log Tes" dan simpan.
1. **Baseline**: rute Speaker HP (tanpa SCO). Catat loss % dan RTT.
2. **TWS**: rute Headset. Bandingkan dengan baseline. Selisih = biaya bentrok SCO vs RFCOMM.
3. **TWS + gangguan**: Wi-Fi/hotspot nyala, HP di saku, jarak 2-3 m.

Log per detik berisi: `rtt, lat, loss, br, recv, lost, underrun, link`.
Baca begini:
- loss rata-rata < 2%: baik. 2-5%: terasa. > 5%: buruk.
- RTT p95 (urutkan kolom rtt) < 120 ms: baik. Lonjakan berkala tiap beberapa detik = tanda rebutan slot.
- `underrun` naik terus: jitter buffer 60 ms kurang. Naikkan `targetFrames` di AudioEngine (3 -> 4/5) lalu ukur lagi.
- `link=RECONNECTING` muncul: RFCOMM putus. Catat waktunya, cocokkan dengan kejadian (jarak, Wi-Fi).
- Baseline bagus tapi TWS jelek -> penyebab bentrok SCO. Baseline juga jelek -> masalah jarak/radio, bukan TWS.
