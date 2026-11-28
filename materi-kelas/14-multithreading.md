# Week 14: Multithreading in Java

Sumber: `Week14 - Multithreading.pdf` (22 halaman) — Afrizal Doewes.
Video terkait di SPADA: https://youtu.be/B_AFlsMSUEw

## 1. Konsep & Terminologi (Slide 2–6)
- **Thread:** *lightweight process*, unit eksekusi terkecil di dalam suatu *process*.
- **Concurrency:** menjalankan beberapa thread secara bergantian (*task switching* pada single-core) atau bersamaan.
- **Parallelism:** mengeksekusi beberapa tugas benar-benar pada saat yang sama (pada *multi-core*).
- Manfaat: performa lebih baik, utilisasi CPU multi-core optimal, dan mendukung *asynchronous / background tasks*.

## 2. Membuat & Menjalankan Thread (Slide 7–9)
1. **Extend class `Thread`** dan override `run()`:
   ```java
   class MyThread extends Thread {
       public void run() {
           System.out.println("Thread is running.");
       }
   }
   MyThread thread = new MyThread();
   thread.start();
   ```
2. **Implement interface `Runnable`** (lalu bungkus dengan `new Thread(task)`):
   ```java
   class MyRunnable implements Runnable {
       public void run() {
           System.out.println("Thread is running.");
       }
   }
   Thread thread = new Thread(new MyRunnable());
   thread.start();
   ```
*(Selalu panggil `.start()`, bukan `.run()` secara langsung, agar berjalan di thread baru.)*

## 3. Siklus Hidup Thread (`Thread.State`, Slide 10–17)
1. **`NEW`**: objek thread baru dibuat (`new Thread()`), belum dipanggil `start()`.
2. **`RUNNABLE`**: setelah `start()` dipanggil — siap berjalan atau sedang berjalan (*Running*) di JVM.
3. **`BLOCKED`**: menunggu *monitor lock* untuk masuk ke blok/method `synchronized`.
4. **`WAITING`**: menunggu tanpa batas waktu sampai thread lain melakukan aksi tertentu (`wait()`, `join()`).
5. **`TIMED_WAITING`**: menunggu dengan batas waktu tertentu (misal `Thread.sleep(long ms)`).
6. **`TERMINATED` (Dead)**: method `run()` selesai atau berhenti; thread mati **tidak dapat** di-`start()` ulang.

## 4. `sleep()` dan `join()` (Slide 18–19)
- **`sleep(ms)`:** menghentikan sementara thread saat ini selama minimal sekian milidetik (dapat melempar `InterruptedException`), lalu kembali ke `RUNNABLE`.
- **`join()`:** membuat thread yang sedang berjalan menunggu sampai thread target (tempat `join()` dipanggil) selesai dieksekusi.

## 5. Thread Synchronization (Slide 20–22)
- Ketika banyak thread mengakses resource/data bersama, dapat terjadi *race condition* / korupsi data.
- Gunakan keyword **`synchronized`** (memanfaatkan *intrinsic lock* milik objek) pada method atau blok kode agar hanya satu thread yang masuk ke *critical section* pada satu waktu:

```java
class Counter {
    private int count = 0;

    public synchronized void increment() {
        count++;
    }

    public synchronized int getCount() {
        return count;
    }
}
```
