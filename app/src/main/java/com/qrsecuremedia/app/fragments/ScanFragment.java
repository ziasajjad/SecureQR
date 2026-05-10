
package com.qrsecuremedia.app.fragments;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.card.MaterialCardView;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.LuminanceSource;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Reader;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;
import com.qrsecuremedia.app.PortraitCaptureActivity;
import com.qrsecuremedia.app.R;
import com.qrsecuremedia.app.utils.CryptoUtil;

import java.io.InputStream;

public class ScanFragment extends Fragment {

    private EditText passwordEditText;
    private ProgressBar progressBar;
    private MaterialCardView scannedDataCard;
    private TextView scannedDataTextView;
    private MaterialCardView resultCard;

    private String qrCodeContent;
    private String decryptedUrl;

    private final ActivityResultLauncher<ScanOptions> qrCodeScanner = registerForActivityResult(new ScanContract(),
            result -> {
                if (result.getContents() != null) {
                    qrCodeContent = result.getContents();
                    scannedDataTextView.setText(qrCodeContent);
                    scannedDataCard.setVisibility(View.VISIBLE);
                    resultCard.setVisibility(View.GONE);
                    Toast.makeText(getContext(), "QR Code Scanned", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(getContext(), "Cancelled", Toast.LENGTH_LONG).show();
                }
            });

    private final ActivityResultLauncher<Intent> imagePicker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                    decodeQrFromUri(result.getData().getData());
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_scan, container, false);

        passwordEditText = view.findViewById(R.id.password_edit_text);
        progressBar = view.findViewById(R.id.progress_bar);
        scannedDataCard = view.findViewById(R.id.scanned_data_card);
        scannedDataTextView = view.findViewById(R.id.scanned_data_textview);
        resultCard = view.findViewById(R.id.result_card);
        Button downloadButton = view.findViewById(R.id.download_button);
        Button scanQrButton = view.findViewById(R.id.scan_qr_button);
        Button uploadQrButton = view.findViewById(R.id.upload_qr_button);
        Button revealLinkButton = view.findViewById(R.id.reveal_link_button);
        Button clearButton = view.findViewById(R.id.clear_button);

        scanQrButton.setOnClickListener(v -> startQrCodeScanner());
        uploadQrButton.setOnClickListener(v -> openImagePicker());
        revealLinkButton.setOnClickListener(v -> revealLink());
        downloadButton.setOnClickListener(v -> downloadFile());
        clearButton.setOnClickListener(v -> clearUi());

        return view;
    }

    private void startQrCodeScanner() {
        clearUi();
        ScanOptions options = new ScanOptions();
        options.setDesiredBarcodeFormats(ScanOptions.QR_CODE);
        options.setPrompt(getString(R.string.scan_qr_code));
        options.setBeepEnabled(true);
        options.setCaptureActivity(PortraitCaptureActivity.class);
        qrCodeScanner.launch(options);
    }

    private void openImagePicker() {
        clearUi();
        Intent intent = new Intent(Intent.ACTION_PICK, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        imagePicker.launch(intent);
    }

    private void clearUi() {
        qrCodeContent = null;
        decryptedUrl = null;
        passwordEditText.setText("");
        scannedDataCard.setVisibility(View.GONE);
        resultCard.setVisibility(View.GONE);
    }

    private void decodeQrFromUri(Uri imageUri) {
        try (InputStream inputStream = requireContext().getContentResolver().openInputStream(imageUri)) {
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
            if (bitmap == null) {
                throw new Exception("Could not decode image");
            }
            int[] intArray = new int[bitmap.getWidth() * bitmap.getHeight()];
            bitmap.getPixels(intArray, 0, bitmap.getWidth(), 0, 0, bitmap.getWidth(), bitmap.getHeight());
            LuminanceSource source = new RGBLuminanceSource(bitmap.getWidth(), bitmap.getHeight(), intArray);
            BinaryBitmap binaryBitmap = new BinaryBitmap(new HybridBinarizer(source));
            Reader reader = new MultiFormatReader();
            Result decodedResult = reader.decode(binaryBitmap);
            qrCodeContent = decodedResult.getText();
            scannedDataTextView.setText(qrCodeContent);
            scannedDataCard.setVisibility(View.VISIBLE);
            resultCard.setVisibility(View.GONE);
            Toast.makeText(getContext(), "QR Code Scanned from image", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            e.printStackTrace();
            qrCodeContent = null; // Clear content on failure
            Toast.makeText(getContext(), "Could not decode QR code from image", Toast.LENGTH_SHORT).show();
        }
    }

    private void revealLink() {
        if (qrCodeContent == null) {
            Toast.makeText(getContext(), "Scan a QR code first", Toast.LENGTH_SHORT).show();
            return;
        }

        String password = passwordEditText.getText().toString();
        if (password.isEmpty()) {
            Toast.makeText(getContext(), "Please enter a password", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            byte[] encryptedUrlBytes = Base64.decode(qrCodeContent, Base64.DEFAULT);
            byte[] decryptedUrlBytes = CryptoUtil.decrypt(encryptedUrlBytes, password);
            decryptedUrl = new String(decryptedUrlBytes, "UTF-8");

            // Make the result card (which now only contains the download button) visible
            resultCard.setVisibility(View.VISIBLE);

        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(getContext(), "Decryption failed. Check the password or QR code.", Toast.LENGTH_LONG).show();
            resultCard.setVisibility(View.GONE);
        }
    }

    private void downloadFile() {
        if (decryptedUrl == null || decryptedUrl.isEmpty()) {
            Toast.makeText(getContext(), "No link available to download", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(decryptedUrl));
            String fileName = decryptedUrl.substring(decryptedUrl.lastIndexOf('/') + 1);
            request.setTitle(fileName);
            request.setDescription("Downloading file...");
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);

            DownloadManager downloadManager = (DownloadManager) requireActivity().getSystemService(Context.DOWNLOAD_SERVICE);
            downloadManager.enqueue(request);

        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(getContext(), "Download failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        } finally {
            progressBar.setVisibility(View.GONE);
        }
    }

}
