# Secure QR - File Sharer

## Project Overview

Secure QR is a native Android application designed for sharing files securely using QR codes. The core concept revolves around encrypting the *link* to a file, rather than the entire file itself, making the process fast, efficient, and secure. A user can select any file, which is then uploaded to a secure Supabase storage bucket. The public URL for that file is then encrypted with a user-provided password and encoded into a QR code. Another user can then scan this QR code, provide the same password to decrypt the URL, and download the original file directly.

The app is built with a clean, modern, and user-friendly interface based on Google's Material 3 design system.

## Project Structure

The project follows a standard Android Gradle project structure:

- **`app/`**: The main application module.
    - **`src/main/java/com/qrsecuremedia/app/`**: Contains the Java source code.
        - **`fragments/`**: Contains the UI fragments (`ShareFragment`, `ScanFragment`) for the main functionalities.
        - **`utils/`**: Contains utility classes like `CryptoUtil`.
        - `ViewPagerAdapter.java`: Manages the tab navigation.
        - `MainActivity.java`: The entry point of the application.
    - **`src/main/res/`**: Contains application resources.
        - **`layout/`**: XML layout files for UI.
        - **`drawable/`**: Images and vector icons.
        - **`values/`**: String, color, and theme definitions.
- **`build.gradle.kts`**: Build configuration files for the project and app module.

## Key Components

- **`MainActivity.java`**: Sets up the main UI with a `ViewPager2` and `TabLayout` to switch between "Share" and "Scan" modes.
- **`ShareFragment.java`**: Handles the file selection, upload to Supabase, URL encryption, and QR code generation.
- **`ScanFragment.java`**: Handles QR code scanning (camera or gallery), password input, URL decryption, and file downloading.
- **`CryptoUtil.java`**: A critical utility class that handles all encryption and decryption operations using AES and PBKDF2.
- **`ViewPagerAdapter.java`**: An adapter that manages the fragments displayed in the `ViewPager2`.

## Features

- **Secure Link Encryption:** Uses robust AES encryption to secure the download link, not the file itself.
- **File Upload:** Seamlessly uploads any selected file to a Supabase storage bucket.
- **QR Code Generation:** Instantly generates a QR code from the encrypted file link.
- **QR Code Scanning:** 
    - Scan QR codes using the device's camera in a portrait-locked view.
    - Upload a QR code image from the device's gallery.
- **Password Protection:** All links are encrypted and decrypted using a user-provided password.
- **Download Manager Integration:** Uses Android's native `DownloadManager` for reliable file downloads with system notifications.
- **Modern UI:**
    - Built with the latest Material 3 design components.
    - Supports both light and dark themes.
    - Responsive and scrollable layouts to prevent keyboard overlap.
    - Clear user feedback with progress indicators and informational text.
- **Share and Save:** 
    - Save generated QR codes to the device's gallery.
    - Share generated QR codes with any app on the device.
- **UX Focused:** Includes features like displaying the selected filename, showing encrypted data on scan, and manual reset buttons for a smooth, reusable experience.

## Encoder & Decoder Workflow Explained

The entire security model is based on encrypting the URL of the uploaded file.

### Encoder (Share) Workflow

1.  **File Selection:** The user selects any file from their device. The app intelligently extracts the original filename and extension.
2.  **File Upload:** The app uploads the **original, unencrypted file** to the `secure-media` bucket in your Supabase project. The file is stored using its original (sanitized) name.
3.  **URL Generation:** After a successful upload, the app constructs the public URL for the newly uploaded file.
4.  **URL Encryption:**
    - The public URL string is converted into bytes.
    - The `CryptoUtil.java` class uses **AES encryption with a PBKDF2-derived key** to encrypt these bytes. PBKDF2 (Password-Based Key Derivation Function 2) is a standard, secure algorithm that converts the user's simple password into a strong cryptographic key, protecting against brute-force attacks.
    - **Key Derivation:** Uses `PBKDF2WithHmacSHA256` with 65,536 iterations and a 256-bit key length.
    - **Salt:** A random 16-byte salt is generated for each encryption to ensure that the same password produces different keys.
    - The output is a byte array containing both the salt and the encrypted data.
5.  **Base64 Encoding:** To safely store this raw binary data in a text-based QR code, the encrypted `byte[]` array is encoded into a **Base64 string**. This is a critical step that prevents data corruption.
6.  **QR Code Generation:** The final Base64 string is encoded into a QR code image and displayed to the user.

### Decoder (Scan) Workflow

1.  **QR Code Scan:** The user scans a QR code with their camera or uploads an image from the gallery. The app extracts the Base64 string from the QR code.
2.  **Display Raw Data:** The app immediately displays the raw (and unreadable) Base64 string to the user, providing instant feedback that the scan was successful.
3.  **Password Entry:** The user enters the password that was used during the encoding step.
4.  **Base64 Decoding & Decryption:**
    - When the user clicks "Get File," the app first decodes the Base64 string from the QR code back into its original raw, encrypted `byte[]` array.
    - The `CryptoUtil.java` class extracts the salt from the beginning of the data.
    - It then regenerates the AES key using the provided password and the extracted salt.
    - Finally, it decrypts the remaining data to retrieve the original URL.
5.  **Download Prompt:** If the decryption is successful, the app does *not* display the sensitive link. Instead, it simply makes a "Download File" button visible, indicating that it is ready.
6.  **File Download:** When the user clicks the "Download File" button, the app passes the decrypted URL to Android's `DownloadManager`, which handles the download process efficiently in the background and shows a system notification.

## Technologies Used

- **UI:**
    - **Java & XML:** The application is built using native Android with Java and XML layouts.
    - **Material 3:** The app's theme, colors, and components are based on the latest Material Design system.
    - **ViewPager2 & TabLayout:** For the main tab-based navigation between the Share and Scan screens.
    - **MaterialCardView, MaterialButton, TextInputLayout:** Used throughout the app for a modern and consistent UI.
    - **ConstraintLayout:** Used for creating complex and responsive layouts, such as the action button group.
- **Backend & Networking:**
    - **Supabase:** Used as the backend for cloud object storage.
    - **HttpURLConnection:** Standard Java library used for reliable file uploads to the Supabase REST endpoint.
- **QR Code Handling:**
    - **ZXING (Zebra Crossing):** The core library used for both generating QR code bitmaps and decoding QR codes from images.
    - **journeyapps/zxing-android-embedded:** A convenient library for launching the camera and handling the scanning UI.
- **Security:**
    - **AES (Advanced Encryption Standard):** The symmetric encryption algorithm used to secure the file URLs.
    - **PBKDF2 (Password-Based Key Derivation Function 2):** Used to derive a strong encryption key from the user's password, enhancing security.
    - **Base64:** Used for safely encoding encrypted binary data into a text-safe string for QR codes.
- **Permissions & File Handling:**
    - **ActivityResultLauncher:** The modern Android API used for handling results from the file picker and camera scanner.
    - **FileProvider:** Used to securely share generated QR code images with other apps.
    - **MediaStore API:** Used to safely save generated QR codes to the device's public gallery.
    - **DownloadManager:** The standard Android service used to handle file downloads from the decrypted URL.

## Setup and Configuration

To build and run this project yourself, you need to configure your own Supabase backend:

1.  **Create a Supabase Project:** Go to [supabase.com](https://supabase.com/) and create a new project.
2.  **Create a Storage Bucket:** 
    - In your Supabase project dashboard, go to the "Storage" section.
    - Create a new bucket and name it **`secure-media`**.
    - Make sure the bucket has **public access enabled** for downloads.
3.  **Get Credentials:**
    - In your Supabase project, go to **Project Settings > API**.
    - Find your **Project URL** and the **`anon` public key**.
4.  **Update `strings.xml`:**
    - Open the file: `app/src/main/res/values/strings.xml`
    - Replace the placeholder values for `supabase_url` and `supabase_key` with your own credentials.

   
