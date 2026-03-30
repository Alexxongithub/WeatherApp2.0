package com.example.weatherapp20;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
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
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class MainActivity extends AppCompatActivity {
    private TextView cityNameText, dateTimeText, temperatureText, humidityText, windText, weatherDescription, suggestionText;
    private ImageView weatherIcon;
    private EditText cityNameInput;
    private ProgressBar progressBar;
    private LinearLayout forecastContainer;
    
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final OkHttpClient client = new OkHttpClient();
    
    private static final String API_KEY = "807f83ad5531178a775a44ac62cee818";
    
    private boolean isMetric = true; // true = °C/kmh, false = °F/mph
    private String currentCity = "Nairobi";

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
        dateTimeText = findViewById(R.id.dateTimeText);
        temperatureText = findViewById(R.id.temperatureText);
        humidityText = findViewById(R.id.humidityText);
        windText = findViewById(R.id.windText);
        weatherDescription = findViewById(R.id.weatherDescription);
        weatherIcon = findViewById(R.id.weatherIcon);
        cityNameInput = findViewById(R.id.cityNameInput);
        progressBar = findViewById(R.id.progressBar);
        suggestionText = findViewById(R.id.suggestionText);
        forecastContainer = findViewById(R.id.forecastContainer);
        Button searchButton = findViewById(R.id.searchButton);
        ImageButton menuButton = findViewById(R.id.menuButton);

        searchButton.setOnClickListener(v -> {
            String cityName = cityNameInput.getText().toString().trim();
            if (!cityName.isEmpty()) {
                currentCity = cityName;
                fetchWeatherData(cityName);
                hideKeyboard();
            } else {
                cityNameInput.setError("Please enter a city name");
            }
        });

        menuButton.setOnClickListener(v -> showSettingsMenu());

        fetchWeatherData(currentCity);
    }

    private void showSettingsMenu() {
        PopupMenu popup = new PopupMenu(this, findViewById(R.id.menuButton));
        String menuTitle = isMetric ? "Switch to Imperial (°F, mph)" : "Switch to Metric (°C, km/h)";
        popup.getMenu().add(menuTitle);
        
        popup.setOnMenuItemClickListener(item -> {
            isMetric = !isMetric;
            fetchWeatherData(currentCity);
            return true;
        });
        popup.show();
    }

    private void fetchWeatherData(String cityName) {
        showLoading(true);
        String units = isMetric ? "metric" : "imperial";
        String currentUrl = "https://api.openweathermap.org/data/2.5/weather?q=" + cityName + "&appid=" + API_KEY + "&units=" + units;
        String forecastUrl = "https://api.openweathermap.org/data/2.5/forecast?q=" + cityName + "&appid=" + API_KEY + "&units=" + units;
        
        executorService.execute(() -> {
            try {
                // Fetch Current Weather
                Request currentRequest = new Request.Builder().url(currentUrl).build();
                Response currentResponse = client.newCall(currentRequest).execute();
                String currentResult = currentResponse.isSuccessful() && currentResponse.body() != null ? currentResponse.body().string() : null;

                // Fetch Forecast
                Request forecastRequest = new Request.Builder().url(forecastUrl).build();
                Response forecastResponse = client.newCall(forecastRequest).execute();
                String forecastResult = forecastResponse.isSuccessful() && forecastResponse.body() != null ? forecastResponse.body().string() : null;

                runOnUiThread(() -> {
                    if (currentResult != null) updateUI(currentResult);
                    if (forecastResult != null) updateForecastUI(forecastResult);
                    showLoading(false);
                });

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
            int timezoneOffset = jsonObject.getInt("timezone");

            JSONArray weatherArray = jsonObject.getJSONArray("weather");
            JSONObject weather = weatherArray.getJSONObject(0);
            String description = weather.getString("description");
            String iconCode = weather.getString("icon");
            String mainCondition = weather.getString("main");

            // Calculate Local Time
            long currentTimeUTC = System.currentTimeMillis();
            long localTimeMillis = currentTimeUTC + (timezoneOffset * 1000L);
            localTimeMillis -= TimeZone.getDefault().getOffset(currentTimeUTC);

            SimpleDateFormat sdf = new SimpleDateFormat("EEEE, hh:mm a", Locale.getDefault());
            String localTime = sdf.format(new Date(localTimeMillis));

            // Load icon
            String iconUrl = "https://openweathermap.org/img/wn/" + iconCode + "@2x.png";
            Glide.with(this).load(iconUrl).into(weatherIcon);

            // Update UI
            cityNameText.setText(jsonObject.getString("name"));
            dateTimeText.setText(localTime);
            
            String tempUnit = isMetric ? "°C" : "°F";
            String windUnit = isMetric ? " km/h" : " mph";

            temperatureText.setText(String.format(Locale.getDefault(), "%.0f%s", temperature, tempUnit));
            humidityText.setText(String.format(Locale.getDefault(), "%d%%", humidity));
            windText.setText(String.format(Locale.getDefault(), "%.1f%s", windSpeed, windUnit));
            
            if (description != null && !description.isEmpty()) {
                weatherDescription.setText(description.substring(0, 1).toUpperCase() + description.substring(1));
            }

            updateSuggestion(mainCondition, temperature);

        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    private void updateForecastUI(String result) {
        try {
            JSONObject jsonObject = new JSONObject(result);
            JSONArray list = jsonObject.getJSONArray("list");
            forecastContainer.removeAllViews();

            String tempUnit = isMetric ? "°C" : "°F";

            // API returns data every 3 hours. We pick one entry per day (midday).
            for (int i = 0; i < list.length(); i += 8) {
                JSONObject dayData = list.getJSONObject(i);
                
                JSONObject main = dayData.getJSONObject("main");
                double temp = main.getDouble("temp");
                
                JSONObject weather = dayData.getJSONArray("weather").getJSONObject(0);
                String desc = weather.getString("main");
                String icon = weather.getString("icon");
                long timestamp = dayData.getLong("dt");

                addForecastCard(timestamp, icon, desc, temp, tempUnit);
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    private void addForecastCard(long timestamp, String iconCode, String description, double temp, String tempUnit) {
        View view = LayoutInflater.from(this).inflate(R.layout.forecast_item, forecastContainer, false);
        
        TextView dayText = view.findViewById(R.id.forecastDay);
        ImageView iconView = view.findViewById(R.id.forecastIcon);
        TextView descText = view.findViewById(R.id.forecastDesc);
        TextView tempText = view.findViewById(R.id.forecastTemp);

        // Format Date
        Date date = new Date(timestamp * 1000L);
        SimpleDateFormat sdf = new SimpleDateFormat("EEE", Locale.getDefault());
        dayText.setText(sdf.format(date));

        // Load Icon via Glide
        String iconUrl = "https://openweathermap.org/img/wn/" + iconCode + "@2x.png";
        Glide.with(this).load(iconUrl).into(iconView);

        descText.setText(description);
        tempText.setText(String.format(Locale.getDefault(), "%.0f%s", temp, tempUnit));

        forecastContainer.addView(view);
    }

    private void updateSuggestion(String condition, double temp) {
        String suggestion;
        double tempInC = isMetric ? temp : (temp - 32) * 5 / 9;
        
        switch (condition.toLowerCase()) {
            case "thunderstorm": suggestion = "Stay indoors! It's safer during lightning."; break;
            case "rain": suggestion = "Don't forget your umbrella!"; break;
            case "clear": suggestion = tempInC > 25 ? "It's hot! Stay hydrated." : "Perfect weather for a walk!"; break;
            case "clouds": suggestion = "It's a bit gloomy. Enjoy the shade!"; break;
            default: suggestion = "Have a great day!"; break;
        }
        suggestionText.setText(suggestion);
    }

    private void showLoading(boolean isLoading) {
        if (progressBar != null) progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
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
