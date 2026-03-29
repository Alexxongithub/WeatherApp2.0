package com.example.weatherapp20;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class MainActivity extends AppCompatActivity {
    private TextView cityNameText, temperatureText, humidityText, windText, weatherDescription, suggestionText;
    private ImageView weatherIcon;
    private EditText cityNameInput;
    private ProgressBar progressBar;
    
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final OkHttpClient client = new OkHttpClient();
    
    private static final String API_KEY = "807f83ad5531178a775a44ac62cee818";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        cityNameText = findViewById(R.id.cityNameText);
        temperatureText = findViewById(R.id.temperatureText);
        humidityText = findViewById(R.id.humidityText);
        windText = findViewById(R.id.windText);
        weatherDescription = findViewById(R.id.weatherDescription);
        weatherIcon = findViewById(R.id.weatherIcon);
        cityNameInput = findViewById(R.id.cityNameInput);
        progressBar = findViewById(R.id.progressBar);
        suggestionText = findViewById(R.id.suggestionText);
        Button searchButton = findViewById(R.id.searchButton);

        searchButton.setOnClickListener(v -> {
            String cityName = cityNameInput.getText().toString().trim();
            if (!cityName.isEmpty()) {
                fetchWeatherData(cityName);
                hideKeyboard();
            } else {
                cityNameInput.setError("Please enter a city name");
            }
        });

        fetchWeatherData("Nairobi");
    }

    private void fetchWeatherData(String cityName) {
        showLoading(true);
        String url = "https://api.openweathermap.org/data/2.5/weather?q=" + cityName + "&appid=" + API_KEY + "&units=metric";
        
        executorService.execute(() -> {
            Request request = new Request.Builder().url(url).build();
            try (Response response = client.newCall(request).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    String result = response.body().string();
                    runOnUiThread(() -> {
                        updateUI(result);
                        showLoading(false);
                    });
                } else {
                    runOnUiThread(() -> {
                        showLoading(false);
                        Toast.makeText(MainActivity.this, "City not found", Toast.LENGTH_SHORT).show();
                    });
                }
            } catch (IOException e) {
                runOnUiThread(() -> {
                    showLoading(false);
                    Toast.makeText(MainActivity.this, "Network error", Toast.LENGTH_SHORT).show();
                });
                e.printStackTrace();
            }
        });
    }

    private void updateUI(String result) {
        try {
            JSONObject jsonObject = new JSONObject(result);
            JSONObject main = jsonObject.getJSONObject("main");
            double temperature = main.getDouble("temp");
            int humidity = main.getInt("humidity");
            double windSpeed = jsonObject.getJSONObject("wind").getDouble("speed");

            JSONArray weatherArray = jsonObject.getJSONArray("weather");
            JSONObject weather = weatherArray.getJSONObject(0);
            String description = weather.getString("description");
            String iconCode = weather.getString("icon");
            String mainCondition = weather.getString("main");

            // Load icon
            String iconUrl = "https://openweathermap.org/img/wn/" + iconCode + "@2x.png";
            Glide.with(this).load(iconUrl).into(weatherIcon);

            // Update UI
            cityNameText.setText(jsonObject.getString("name"));
            temperatureText.setText(String.format(Locale.getDefault(), "%.0f°C", temperature));
            humidityText.setText(String.format(Locale.getDefault(), "%d%%", humidity));
            windText.setText(String.format(Locale.getDefault(), "%.1f km/h", windSpeed));
            
            if (description != null && !description.isEmpty()) {
                weatherDescription.setText(description.substring(0, 1).toUpperCase() + description.substring(1));
            }

            // Update Smart Suggestion
            updateSuggestion(mainCondition, temperature);

        } catch (JSONException e) {
            e.printStackTrace();
            Toast.makeText(this, "Error parsing data", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateSuggestion(String condition, double temp) {
        String suggestion;
        switch (condition.toLowerCase()) {
            case "thunderstorm":
                suggestion = "Stay indoors! It's safer during lightning. Unplug sensitive electronics.";
                break;
            case "drizzle":
            case "rain":
                suggestion = "Don't forget your umbrella! A waterproof jacket is also a good idea.";
                break;
            case "snow":
                suggestion = "Wear warm layers and boots. Watch out for slippery paths!";
                break;
            case "clear":
                if (temp > 25) {
                    suggestion = "It's a beautiful hot day! Wear sunscreen and stay hydrated.";
                } else {
                    suggestion = "Perfect weather for a walk or some outdoor activity!";
                }
                break;
            case "clouds":
                suggestion = "It's a bit gloomy. A light sweater might be comfortable.";
                break;
            case "mist":
            case "smoke":
            case "haze":
            case "fog":
                suggestion = "Visibility is low. Drive carefully and keep your lights on.";
                break;
            default:
                suggestion = "Check the forecast before heading out. Have a great day!";
                break;
        }
        suggestionText.setText(suggestion);
    }

    private void showLoading(boolean isLoading) {
        if (progressBar != null) {
            progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        }
    }

    private void hideKeyboard() {
        View view = this.getCurrentFocus();
        if (view != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executorService.shutdown();
    }
}
