
package com.qrsecuremedia.app.fragments;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.util.Base64;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.qrsecuremedia.app.R;
import com.qrsecuremedia.app.utils.CryptoUtil;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ShareFragment extends Fragment {

    private EditText passwordEditText;
    private ImageView qrCodeImageView;
    private ProgressBar progressBar;
    private LinearLayout actionsLayout;
    private MaterialButton generateQrButton;
    private TextView selectedFileTextView;
    private Button clearButton;

    private Uri selectedFileUri;

    private final ActivityResultLauncher<Intent> filePicker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                    selectedFileUri = result.getData().getData();
                    String fileName = getFileName(selectedFileUri);
                    selectedFileTextView.setText("Selected: " + fileName);
                    selectedFileTextView.setVisibility(View.VISIBLE);
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_share, container, false);

        passwordEditText = view.findViewById(R.id.password_edit_text);
        qrCodeImageView = view.findViewById(R.id.qr_code_image_view);
        progressBar = view.findViewById(R.id.progress_bar);
        actionsLayout = view.findViewById(R.id.actions_layout);
        generateQrButton = view.findViewById(R.id.generate_qr_button);
        selectedFileTextView = view.findViewById(R.id.selected_file_textview);
        clearButton = view.findViewById(R.id.clear_button);
        Button selectFileButton = view.findViewById(R.id.select_file_button);
        Button saveQrButton = view.findViewById(R.id.save_qr_button);
        Button shareQrButton = view.findViewById(R.id.share_qr_button);

        selectFileButton.setOnClickListener(v -> openFilePicker());
        generateQrButton.setOnClickListener(v -> generateQrCode());
        saveQrButton.setOnClickListener(v -> saveQrCodeToGallery());
        shareQrButton.setOnClickListener(v -> shareQrCode());
        clearButton.setOnClickListener(v -> clearUi());

        return view;
    }

    private void openFilePicker() {
        clearUi();
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        filePicker.launch(intent);
    }

    private void generateQrCode() {
        if (selectedFileUri == null) {
            Toast.makeText(getContext(), "Please select a file first", Toast.LENGTH_SHORT).show();
            return;
        }

        String password = passwordEditText.getText().toString();
        if (password.isEmpty()) {
            Toast.makeText(getContext(), "Please enter a password", Toast.LENGTH_SHORT).show();
            return;
        }

        // --- Start of UI feedback --- 
        generateQrButton.setEnabled(false);
        generateQrButton.setText(R.string.generating);
        progressBar.setVisibility(View.VISIBLE);
        qrCodeImageView.setImageBitmap(null);
        actionsLayout.setVisibility(View.GONE);
        clearButton.setVisibility(View.GONE);
        // --- End of UI feedback ---

        ExecutorService executor = Executors.newSingleThreadExecutor();
        Handler handler = new Handler(Looper.getMainLooper());

        executor.execute(() -> {
            try {
                String fileName = getFileName(selectedFileUri);
                InputStream inputStream = requireContext().getContentResolver().openInputStream(selectedFileUri);
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buffer = new byte[1024];
                int len;
                while ((len = inputStream.read(buffer)) != -1) {
                    baos.write(buffer, 0, len);
                }
                byte[] fileData = baos.toByteArray();

                String supabaseUrl = getString(R.string.supabase_url);
                String supabaseKey = getString(R.string.supabase_key);
                URL url = new URL(supabaseUrl + "/storage/v1/object/secure-media/" + fileName);

                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Authorization", "Bearer " + supabaseKey);
                connection.setRequestProperty("Content-Type", "application/octet-stream");
                connection.setDoOutput(true);

                try (OutputStream os = connection.getOutputStream()) {
                    os.write(fileData, 0, fileData.length);
                }

                int responseCode = connection.getResponseCode();
                Log.d("ShareFragment", "Upload Response Code: " + responseCode);

                if (responseCode == HttpURLConnection.HTTP_OK) {
                    String fileUrl = supabaseUrl + "/storage/v1/object/public/secure-media/" + fileName;
                    byte[] encryptedUrlBytes = CryptoUtil.encrypt(fileUrl.getBytes("UTF-8"), password);
                    String qrData = Base64.encodeToString(encryptedUrlBytes, Base64.DEFAULT);

                    Bitmap bitmap = generateQrBitmap(qrData);
                    handler.post(() -> {
                        qrCodeImageView.setImageBitmap(bitmap);
                        actionsLayout.setVisibility(View.VISIBLE);
                        clearButton.setVisibility(View.VISIBLE);
                    });
                } else {
                    throw new Exception("Upload failed with response code: " + responseCode);
                }

            } catch (Exception e) {
                e.printStackTrace();
                handler.post(() -> Toast.makeText(getContext(), "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            } finally {
                handler.post(() -> {
                    // --- Restore UI state ---
                    progressBar.setVisibility(View.GONE);
                    generateQrButton.setEnabled(true);
                    generateQrButton.setText(R.string.generate_qr_code);
                    // --- End of restore ---
                });
            }
        });
        executor.shutdown();
    }

    private void clearUi() {
        selectedFileUri = null;
        passwordEditText.setText("");
        selectedFileTextView.setVisibility(View.GONE);
        selectedFileTextView.setText("");
        qrCodeImageView.setImageBitmap(null);
        actionsLayout.setVisibility(View.GONE);
        clearButton.setVisibility(View.GONE);
    }

    private String getFileName(Uri uri) {
        String result = null;
        if (uri.getScheme().equals("content")) {
            try (Cursor cursor = requireContext().getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (index != -1) {
                        result = cursor.getString(index);
                    }
                }
            }
        }
        if (result == null) {
            result = uri.getPath();
            int cut = result.lastIndexOf('/');
            if (cut != -1) {
                result = result.substring(cut + 1);
            }
        }
        // Sanitize the filename to be safe for a URL path
        return result.replaceAll("[\\/?%*:|\\\"<> ]", "_");
    }

    private Bitmap generateQrBitmap(String content) throws WriterException {
        QRCodeWriter writer = new QRCodeWriter();
        BitMatrix bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, 512, 512);
        int width = bitMatrix.getWidth();
        int height = bitMatrix.getHeight();
        Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                bmp.setPixel(x, y, bitMatrix.get(x, y) ? Color.BLACK : Color.WHITE);
            }
        }
        return bmp;
    }

    private void saveQrCodeToGallery() {
        Bitmap bitmap = getQrBitmap();
        if (bitmap == null) return;

        String fileName = "QRCode_" + System.currentTimeMillis() + ".png";
        try (OutputStream fos = getOutputStream(fileName)) {
            if (fos != null) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
                Toast.makeText(getContext(), "QR Code saved to Gallery", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(getContext(), "Failed to save QR Code", Toast.LENGTH_SHORT).show();
        }
    }

    private void shareQrCode() {
        Bitmap bitmap = getQrBitmap();
        if (bitmap == null) return;

        try {
            File cachePath = new File(requireContext().getCacheDir(), "images");
            cachePath.mkdirs();
            File imageFile = new File(cachePath, "qr_code_to_share.png");

            try (FileOutputStream fos = new FileOutputStream(imageFile)) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
            }

            Uri contentUri = FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".fileprovider", imageFile);
            if (contentUri == null) {
                throw new Exception("Could not get file provider URI");
            }

            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("image/png");
            shareIntent.putExtra(Intent.EXTRA_STREAM, contentUri);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(shareIntent, "Share QR Code"));

        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(getContext(), "Failed to share QR Code", Toast.LENGTH_SHORT).show();
        }
    }

    private Bitmap getQrBitmap() {
        BitmapDrawable drawable = (BitmapDrawable) qrCodeImageView.getDrawable();
        if (drawable == null || drawable.getBitmap() == null) {
            Toast.makeText(getContext(), "QR code image not available", Toast.LENGTH_SHORT).show();
            return null;
        }
        return drawable.getBitmap();
    }

    private OutputStream getOutputStream(String fileName) throws Exception {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES);
            Uri uri = requireContext().getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            return requireContext().getContentResolver().openOutputStream(uri);
        } else {
            String imagesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES).toString();
            File image = new File(imagesDir, fileName);
            return new FileOutputStream(image);
        }
    }
}
