# Vendor Bill Calculator — Android app

A native Android app that shows the Vendor Bill Calculator full screen.
It works fully offline and doesn't ask for internet permission.
The calculator page is in `app/src/main/assets/index.html`.

## Get the APK — option A: GitHub (nothing to install)

1. Create a new repository on github.com (it can be private).
2. Upload everything in this folder, including the hidden `.github` folder,
   using "Add file → Upload files" (drag the folder contents in).
3. Open the **Actions** tab. The **Build APK** job starts by itself
   (or click **Build APK → Run workflow**). It takes about 3–5 minutes.
4. Open the finished run and download **VendorBillCalculator-apk** under *Artifacts*.
   Unzip it to get `VendorBillCalculator.apk`.

## Get the APK — option B: Android Studio

1. Install Android Studio (free) and open this folder with **File → Open**.
2. Let it finish syncing (the first time it downloads the Android tools).
3. Choose **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
4. Click **locate** in the pop-up: the file is `app/build/outputs/apk/debug/app-debug.apk`.

## Install on the phone

Copy the APK to the phone, tap it, and allow "Install unknown apps" for your file manager
when Android asks. Play Protect may show a warning because the app isn't from the Play Store —
choose **Install anyway**.

## Updating the calculator

Replace `app/src/main/assets/index.html` with a new version of the calculator page,
raise `versionCode` in `app/build.gradle`, and build again.
