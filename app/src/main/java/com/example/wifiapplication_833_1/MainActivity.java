package com.example.wifiapplication_833_1;

import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.AxisBase;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.ValueFormatter;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = MainActivity.class.getSimpleName();
    private Button connectButton;
    Socket clientSocket;
    private PrintWriter clientPrintWriter;
    private InputStreamReader clientInputStream;
    private String smsg = "";

    private LineChart lineChart;
    private Spinner timeRangeSpinner;
    // 分别存储四条折线的数据
    private ArrayList<Entry> temperatureEntries = new ArrayList<>();
    private ArrayList<Entry> humidityEntries = new ArrayList<>();
    private ArrayList<Entry> co2Entries = new ArrayList<>();
    private ArrayList<Entry> phEntries = new ArrayList<>();

    // 对应的数据集
    private LineDataSet tempDataSet, humidityDataSet, co2DataSet, phDataSet;
    private LineData lineData;
    int i_cnt = 0;
    ArrayList<LineDataSet> dataSets;
    // 模拟数据的时间戳起点

    // 修改：使用实际时间戳而不是计数器
    private long startTime = System.currentTimeMillis();
    private long lastDataTime = System.currentTimeMillis(); // 记录最后数据时间

//    private int dataCount = 0; // 数据点计数器

    private Handler handler2 = new Handler();
    private Runnable dataUpdateRunnable;
    private static final long UPDATE_INTERVAL = 1000; // 更新间隔：1秒


    private void initViews() {
        connectButton = (Button) findViewById(R.id.connectButton);
        lineChart = findViewById(R.id.lineChart);
        timeRangeSpinner = findViewById(R.id.timeRangeSpinner);
    }



    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        initViews();

        setupChart();   //初始化图表
        setupTimeRangeSelector();
//        startRealtimeUpdates(); // 开始模拟实时数据更新
    }
    // 自定义X轴时间格式化
    // 修正：正确的X轴时间格式化器
    private class TimeAxisFormatter extends ValueFormatter {
        private final SimpleDateFormat mFormat = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());

        @Override
        public String getAxisLabel(float value, AxisBase axis) {
            // value现在是毫秒时间戳，直接使用
            return mFormat.format(new Date((long) value));
        }
    }

    private void startRealtimeUpdates() {
        dataUpdateRunnable = new Runnable() {
            @Override
            public void run() {
                addNewDataPoint(); // 添加新的数据点
                handler2.postDelayed(this, UPDATE_INTERVAL);
            }
        };
        handler2.post(dataUpdateRunnable); // 开始更新循环
    }

    private void addNewDataPoint() {
        // 获取当前时间戳（相对于startTime的秒数）

//        // 模拟生成新的传感器数据 (这里应替换为真实数据源，如蓝牙、网络API)
//        float newTemp = (float) (20 + 10 * Math.sin(dataCount * 0.1)); // 模拟温度波动
//        float newHumidity = (float) (50 + 10 * Math.cos(dataCount * 0.05));
//        float newCO2 = (float) (400 + 50 * Math.sin(dataCount * 0.02));
//        float newPH = (float) (7.0 + 0.5 * Math.sin(dataCount * 0.03));
//
//        // 为每条折线添加新的数据点
//        temperatureEntries.add(new Entry(currentTimeInSeconds, newTemp++));
//        humidityEntries.add(new Entry(currentTimeInSeconds, newHumidity++));
//        co2Entries.add(new Entry(currentTimeInSeconds, newCO2++));
//        phEntries.add(new Entry(currentTimeInSeconds, newPH++));

        // 限制数据点数量，根据选择的时间范围进行清理
        pruneDataAccordingToTimeRange();

        // 通知图表数据已更改
        lineData.notifyDataChanged();
        lineChart.notifyDataSetChanged();
        lineChart.invalidate(); // 请求重绘UI

    }
    private void setupTimeRangeSelector() {
        // 设置时间范围选择监听器
        timeRangeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                // 当用户选择不同时间范围时，触发数据修剪和图表更新
                pruneDataAccordingToTimeRange();
//                updateChartAxis(); // 更新坐标轴范围
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }



    private void pruneDataAccordingToTimeRange() {
        String selectedRange = (String) timeRangeSpinner.getSelectedItem();
        long currentMaxDataPoints;

        // 根据选择确定要保留的最大数据点数
        if (selectedRange.equals("最近一天")) {
            currentMaxDataPoints = 24 * 60 * 60 / (UPDATE_INTERVAL / 1000); // 一天内的数据点数
        } else if (selectedRange.equals("最近一周")) {
            currentMaxDataPoints = 7 * 24 * 60 * 60 / (UPDATE_INTERVAL / 1000); // 一周内的数据点数
        } else {
            // 默认"最近一小时"
            currentMaxDataPoints = 60 * 60 / (UPDATE_INTERVAL / 1000); // 一小时内的数据点数
        }

        // 修剪每条折线的数据，只保留最近的数据点
        pruneDataSet(temperatureEntries, currentMaxDataPoints);
        pruneDataSet(humidityEntries, currentMaxDataPoints);
        pruneDataSet(co2Entries, currentMaxDataPoints);
        pruneDataSet(phEntries, currentMaxDataPoints);
    }

    private void pruneDataSet(ArrayList<Entry> entries, long maxCount) {
        // 如果数据点数量超过最大值，从头部移除最旧的数据
        while (entries.size() > maxCount) {
            entries.remove(0);
        }
    }

    private void setupChart() {
        // 1. 基本图表设置
        lineChart.setDrawGridBackground(false);
        lineChart.getDescription().setEnabled(false); // 不显示描述
        lineChart.setTouchEnabled(true);
        lineChart.setDragEnabled(true);
        lineChart.setScaleEnabled(true);
        lineChart.setPinchZoom(true);

        // 1. 基本图表设置保持不变...

        // 2. 配置X轴（时间轴）- 修正配置
        XAxis xAxis = lineChart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);

        // 修正：使用毫秒单位的粒度设置
        xAxis.setGranularity(30 * 1000f); // 30000毫秒 = 30秒
        xAxis.setGranularityEnabled(true);
        xAxis.setLabelCount(6, true);
        xAxis.setLabelRotationAngle(-45f);
        xAxis.setValueFormatter(new TimeAxisFormatter()); // 使用修正后的格式化器

        // 3. Y轴配置保持不变...

        // 4. 初始化数据集保持不变...

        // 5. 设置初始可见范围（最近10分钟）
        long tenMinutesAgo = System.currentTimeMillis() - (10 * 60 * 1000);
        lineChart.setVisibleXRange(10 * 60 * 1000, 10 * 60 * 1000); // 固定显示10分钟范围

        // 2. 配置X轴（时间轴）
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setGranularity(1f); // 设置最小间隔
        xAxis.setValueFormatter(new TimeAxisFormatter()); // 自定义时间格式化

        // 3. 配置左侧Y轴
//        YAxis leftAxis = lineChart.getAxisLeft();
//        leftAxis.setAxisMinimum(0f);
        // 获取左侧Y轴
        YAxis leftAxis = lineChart.getAxisLeft();

// 1. 启用Y轴自动缩放（核心）
        lineChart.setAutoScaleMinMaxEnabled(true); // [2][4]

// 2. 启用粒度控制并设置最小间隔
        leftAxis.setGranularityEnabled(true); // [5]
        leftAxis.setGranularity(1f); // 根据你的数据精度调整，例如温度0.1，pH值0.01

// 3. (可选) 设置一个合理的起始最小值，避免数据全为0时刻度从0以下开始
// leftAxis.setAxisMinimum(0f);

// 4. 禁用右侧Y轴，避免干扰
        lineChart.getAxisRight().setEnabled(false);


        // 4. 禁用右侧Y轴
        lineChart.getAxisRight().setEnabled(false);

        // 5. 初始化四条折线的数据集合并设置样式
        tempDataSet = createDataSet(temperatureEntries, "温度", Color.RED);
        humidityDataSet = createDataSet(humidityEntries, "湿度", Color.BLUE);
        co2DataSet = createDataSet(co2Entries, "二氧化碳", Color.GREEN);
        phDataSet = createDataSet(phEntries, "pH值", Color.MAGENTA);

        // 6. 将数据集合并到LineData中
        lineData = new LineData();
        lineData.addDataSet(tempDataSet);
        lineData.addDataSet(humidityDataSet);
        lineData.addDataSet(co2DataSet);
        lineData.addDataSet(phDataSet);

        // 7. 将数据设置给图表
        lineChart.setData(lineData);
    }


    // 修正：统一的数据添加方法，使用实际时间戳
    private void addDataPoint(float temperature, float humidity, float co2, float ph) {
        try {
            long currentTimeMillis = System.currentTimeMillis();

            // 确保时间戳是正数
            if (currentTimeMillis <= 0) {
                currentTimeMillis = System.currentTimeMillis();
            }

            // 添加新数据点（使用毫秒时间戳）
            temperatureEntries.add(new Entry(currentTimeMillis, temperature));
            humidityEntries.add(new Entry(currentTimeMillis, humidity));
            co2Entries.add(new Entry(currentTimeMillis, co2));
            phEntries.add(new Entry(currentTimeMillis, ph));

            // 修剪旧数据
            pruneOldData();

            // 刷新图表
            refreshChart();

            lastDataTime = currentTimeMillis;
        } catch (Exception e) {
            Log.e(TAG, "添加数据点时出错", e);
        }
    }

    // 修正：基于时间的智能数据修剪

    // 修正后的pruneOldData方法
    private void pruneOldData() {
        long cutoffTime = System.currentTimeMillis() - getTimeRangeInMillis();

        // 安全地修剪数据，避免并发修改异常
        pruneDataSetSafely(temperatureEntries, cutoffTime);
        pruneDataSetSafely(humidityEntries, cutoffTime);
        pruneDataSetSafely(co2Entries, cutoffTime);
        pruneDataSetSafely(phEntries, cutoffTime);
    }

    private void pruneDataSetSafely(ArrayList<Entry> entries, long cutoffTime) {
        if (entries == null || entries.isEmpty()) {
            return;
        }

        // 使用迭代器安全删除
        Iterator<Entry> iterator = entries.iterator();
        while (iterator.hasNext()) {
            Entry entry = iterator.next();
            if (entry != null && entry.getX() < cutoffTime) {
                iterator.remove();
            }
        }
    }

    // 修正：根据选择的时间范围返回毫秒数
    private long getTimeRangeInMillis() {
        try {
            String selectedRange = (String) timeRangeSpinner.getSelectedItem();
            long range;

            if (selectedRange.equals("最近一天")) {
                range = 24 * 60 * 60 * 1000L;
            } else if (selectedRange.equals("最近一周")) {
                range = 7 * 24 * 60 * 60 * 1000L;
            } else {
                range = 60 * 60 * 1000L;
            }

            // 确保返回正数
            return Math.max(1000, range); // 最小1秒
        } catch (Exception e) {
            // 默认返回1小时
            return 60 * 60 * 1000L;
        }
    }


    // 修正：统一的图表刷新方法

    private void refreshChart() {
        try {
            // 安全检查
            if (lineData == null || lineChart == null) {
                return;
            }

            // 通知数据变化
            lineData.notifyDataChanged();
            lineChart.notifyDataSetChanged();

            // 安全地滚动到最新数据
            if (!temperatureEntries.isEmpty()) {
                Entry lastEntry = temperatureEntries.get(temperatureEntries.size() - 1);
                if (lastEntry != null) {
                    float latestTime = lastEntry.getX();
                    // 确保时间戳是合理的正数
                    if (latestTime > 0) {
                        lineChart.moveViewToX(latestTime);
                    }
                }
            }

            lineChart.invalidate();
        } catch (Exception e) {
            Log.e(TAG, "刷新图表时出错", e);
        }
    }


    // 辅助方法：创建并配置一个LineDataSet
    private LineDataSet createDataSet(ArrayList<Entry> entries, String label, int color) {
        LineDataSet dataSet = new LineDataSet(entries, label);
        dataSet.setColor(color);
        dataSet.setCircleColor(color);
        dataSet.setLineWidth(1.5f);
        dataSet.setCircleRadius(3f);
        dataSet.setDrawCircleHole(false);
        dataSet.setValueTextSize(10f);
        dataSet.setDrawValues(false); // 不在点上显示数值，避免拥挤
        return dataSet;
    }

//    private void updateChartAxis() {
//        // 调整X轴范围，使其显示最新数据
//        if (dataCount > 0) {
//            XAxis xAxis = lineChart.getXAxis();
//            String selectedRange = (String) timeRangeSpinner.getSelectedItem();
//
//            float axisMinimum, axisMaximum;
//
//            if (selectedRange.equals("最近一天") || selectedRange.equals("最近一周")) {
//                // 对于较长时间范围，显示完整的时间窗口
//                axisMinimum = Math.max(0, dataCount - getMaxDataPointsForSelectedRange());
//                axisMaximum = dataCount;
//            } else {
//                // 对于一小时范围，可以显示完整窗口或动态滚动
//                axisMinimum = Math.max(0, dataCount - 3600); // 显示最近3600秒（1小时）
//                axisMaximum = dataCount;
//            }
//
//            xAxis.setAxisMinimum(axisMinimum);
//            xAxis.setAxisMaximum(axisMaximum);
//
//            // 通知图表视图更新
//            lineChart.notifyDataSetChanged();
//            lineChart.invalidate();
//        }
//    }

    private int getMaxDataPointsForSelectedRange() {
        String selectedRange = (String) timeRangeSpinner.getSelectedItem();
        if (selectedRange.equals("最近一天")) {
            return 24 * 60 * 60; // 一天的总秒数
        } else if (selectedRange.equals("最近一周")) {
            return 7 * 24 * 60 * 60; // 一周的总秒数
        } else {
            return 60 * 60; // 一小时的总秒数
        }
    }
    /**
     * 重写事件分发
     */
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN) {
            View v = getCurrentFocus();
            if (isShouldHideKeyboard(v, ev)) {
                v.clearFocus();//清除Edittext的焦点从而让光标消失
                hideKeyboard(v.getWindowToken());
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    /**
     * 根据EditText所在坐标和用户点击的坐标相对比，来判断是否隐藏键盘，因为当用户点击EditText时则不能隐藏
     *
     * @param v
     * @param event
     * @return
     */
    private boolean isShouldHideKeyboard(View v, MotionEvent event) {
        boolean vinstanceof;
        if (v != null && (v instanceof EditText)) {
            int[] l = {0, 0};
            v.getLocationOnScreen(l);
            ;
            int left = l[0],
                    top = l[1],
                    bottom = top + v.getHeight(),
                    right = left + v.getWidth();
            if (event.getRawX() > left && event.getRawX() < right
                    && event.getRawY() > top && event.getRawY() < bottom) {
                //点击EditText的时候不做隐藏处理
                return false;
            } else {
                return true;
            }
        }
        //如果焦点不是EditText则忽略，这个发生在视图刚绘制完，第一个焦点不在EditText上，和用户用轨迹球选择其他的焦点
        return false;
    }

    /**
     * 获取InputMethodManager，隐藏软键盘
     *
     * @param token
     */
    private void hideKeyboard(IBinder token) {

        if (token != null) {
            //若token不为空则获取输入法管理器使其隐藏输入法键盘
            InputMethodManager im = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            im.hideSoftInputFromWindow(token, InputMethodManager.HIDE_NOT_ALWAYS);
        }
    }

    boolean isConnect = true;

    public void onConnectButtonClicked(View view) {
        connectButton.setEnabled(false);
        if (connectButton.getText().toString().equals("连接")) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        // clientSocket = new Socket(ipStr, port);
                        clientSocket = new Socket("192.168.4.1", 8080);
                        clientSocket.setSoTimeout(6000);
                        clientPrintWriter = new PrintWriter(new BufferedWriter(new OutputStreamWriter(clientSocket.getOutputStream(), "UTF-8")), true);
                        clientInputStream = new InputStreamReader(clientSocket.getInputStream());

                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                connectButton.setEnabled(true);
                                connectButton.setText("断开");
                            }
                        });
                        isConnect = true;
                        while (isConnect && !clientSocket.isClosed() && !clientSocket.isInputShutdown()) {
                            try {
                                char buff[] = new char[4096];
                                int rcvLen = clientInputStream.read(buff);
                                if (rcvLen != -1) {
                                    String rcvMsg = new String(buff, 0, rcvLen);
                                    Log.i(TAG, "run:收到消息: " + rcvMsg);
                                    smsg += rcvMsg;   //写入接收缓存
                                    handler.sendMessage(handler.obtainMessage());
                                } else {
                                    break;
                                }
                            } catch (Exception e) {
                            }
//                                String receiveMsg = clientInputStream.readLine();
//                                if (receiveMsg != null) {
//                                    Log.d(TAG, "receiveMsg:" + receiveMsg);
//                                    smsg+=receiveMsg;   //写入接收缓存
//                                    handler.sendMessage(handler.obtainMessage());
//                                }
                        }
                        Log.e(TAG, "client socket close!");
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                connectButton.setEnabled(true);
                                connectButton.setText("连接");
                            }
                        });
                        try {
                            clientSocket.close();
                        } catch (Exception e) {
                        }
                    } catch (final Exception e) {
                        e.printStackTrace();
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(MainActivity.this, e.getMessage(), Toast.LENGTH_SHORT).show();
                                connectButton.setEnabled(true);
                                connectButton.setText("连接");
                            }
                        });
                        Log.e(TAG, ("connectService:" + e.getMessage()));   //如果Socket对象获取失败，即连接建立失败，会走到这段逻辑
                    }
                }
            }).start();
        } else if (connectButton.getText().toString().equals("断开")) {
//                connectButton.setEnabled(true);
            isConnect = false;
        }
    }

    public void onExitClicked(View view) {
        if (clientSocket != null)  //关闭连接socket
            try {
                clientSocket.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        finish();     //退出APP
    }

    public void onAutoButtonClicked(View view) {
        if (clientSocket == null || clientPrintWriter == null) {
            Toast.makeText(this, "请先连接", Toast.LENGTH_SHORT).show();
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                clientPrintWriter.println("auto" + "\r\n");
                clientPrintWriter.flush();
            }
        }).start();
    }

    public void onManualButtonClicked(View view) {
        if (clientSocket == null || clientPrintWriter == null) {
            Toast.makeText(this, "请先连接", Toast.LENGTH_SHORT).show();
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                clientPrintWriter.println("manual" + "\r\n");
                clientPrintWriter.flush();
            }
        }).start();
    }

    public void onTFButtonClicked(View view) {
        if (clientSocket == null || clientPrintWriter == null) {
            Toast.makeText(this, "请先连接", Toast.LENGTH_SHORT).show();
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                clientPrintWriter.println("tf" + "\r\n");
                clientPrintWriter.flush();
            }
        }).start();
    }

    public void onLEDButtonClicked(View view) {
        if (clientSocket == null || clientPrintWriter == null) {
            Toast.makeText(this, "请先连接", Toast.LENGTH_SHORT).show();
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                clientPrintWriter.println("led" + "\r\n");
                clientPrintWriter.flush();
            }
        }).start();
    }

    public void onFSButtonClicked(View view) {
        if (clientSocket == null || clientPrintWriter == null) {
            Toast.makeText(this, "请先连接", Toast.LENGTH_SHORT).show();
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                clientPrintWriter.println("fs" + "\r\n");
                clientPrintWriter.flush();
            }
        }).start();
    }

    public void onSWButtonClicked(View view) {
        if (clientSocket == null || clientPrintWriter == null) {
            Toast.makeText(this, "请先连接", Toast.LENGTH_SHORT).show();
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                clientPrintWriter.println("sw" + "\r\n");
                clientPrintWriter.flush();
            }
        }).start();
    }

    public void onCHButtonClicked(View view) {
        if (clientSocket == null || clientPrintWriter == null) {
            Toast.makeText(this, "请先连接", Toast.LENGTH_SHORT).show();
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                clientPrintWriter.println("ch" + "\r\n");
                clientPrintWriter.flush();
            }
        }).start();
    }
    private void pruneOldData(ArrayList<Entry> entries, int maxPoints) {
        while (entries.size() > maxPoints) {
            entries.remove(0);
        }
    }

    private int getMaxDataPoints() {
        // 根据选择的时间范围返回最大数据点数
        // 这里假设1小时，每秒一个点 = 3600个点
        return 3600;
    }



    private void startDataUpdateTimer() {
        dataUpdateRunnable = new Runnable() {
            @Override
            public void run() {
                // 这里可以添加定时逻辑，比如定期清理数据等
                handler2.postDelayed(this, UPDATE_INTERVAL);
            }
        };
        handler2.post(dataUpdateRunnable);
    }

    // 在你的数据接收方法中调用这个函数
    public void onDataReceived(String data) {
        Message msg = handler.obtainMessage();
        msg.obj = data;
        handler.sendMessage(msg);
    }

    //消息处理队列
    Handler handler = new Handler() {
        public void handleMessage(Message msg) {
            super.handleMessage(msg);

            int intIndex1 = smsg.indexOf("$temp:");
//            float temperature, humidity, co2, ph;
            if (intIndex1 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewTemperature);
                textView.setText(str.substring(intIndex1 + 6, str.indexOf("#", intIndex1)));
                String tempStr = str.substring(intIndex1 + 6, str.indexOf("#", intIndex1));
                //温度 TODO


//                float temperature =   Float.parseFloat(str.substring(intIndex1 + 6, str.indexOf("#", intIndex1)));

                try {
                    float temperature = Float.parseFloat(tempStr);

                    // 解析其他传感器数据
                    float humidity = 0, co2 = 0, ph = 0;

                    int intIndex2 = smsg.indexOf("$humi:");
                    if (intIndex2 != -1) {
                        String humiStr = smsg.substring(intIndex2 + 6, smsg.indexOf("#", intIndex2));
                        humidity = Float.parseFloat(humiStr);
                    }

                    int intIndex3 = smsg.indexOf("$coo:");
                    if (intIndex3 != -1) {
                        String co2Str = smsg.substring(intIndex3 + 5, smsg.indexOf("#", intIndex3));
                        co2 = Float.parseFloat(co2Str);
                    }

                    int intIndex4 = smsg.indexOf("$ph:");
                    if (intIndex4 != -1) {
                        String phStr = smsg.substring(intIndex4 + 4, smsg.indexOf("#", intIndex4));
                        ph = Float.parseFloat(phStr);
                    }

                    // 一次性添加所有数据点
                    addDataPoint(temperature, humidity, co2, ph);

                } catch (NumberFormatException e) {
                    Log.e(TAG, "数据格式错误", e);
                }

            }

            int intIndex2 = smsg.indexOf("$humi:");
            if (intIndex2 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewHumi);
                textView.setText(str.substring(intIndex2 + 6, str.indexOf("#", intIndex2)));
                //湿度 TODO
//                humidityEntries.add(new Entry(i_cnt++, Float.valueOf(str.substring(intIndex2 + 6, str.indexOf("#", intIndex2)))));
                float  humidity =   Float.valueOf(str.substring(intIndex2 + 6, str.indexOf("#", intIndex2)));

            }

            int intIndex3 = smsg.indexOf("$coo:");
            if (intIndex3 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewCO2);
                textView.setText(str.substring(intIndex3 + 5, str.indexOf("#", intIndex3)));
                //co2 TODO
//                co2Entries.add(new Entry(i_cnt++, Float.valueOf(str.substring(intIndex3 + 5, str.indexOf("#", intIndex3)))));
                float    co2 =   Float.valueOf(str.substring(intIndex3 + 5, str.indexOf("#", intIndex3)));

            }

            int intIndex4 = smsg.indexOf("$ph:");
            if (intIndex4 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewPh);
                textView.setText(str.substring(intIndex4 + 4, str.indexOf("#", intIndex4)));
                //ph TODO
//                phEntries.add(new Entry(i_cnt++, Float.valueOf(str.substring(intIndex4 + 4, str.indexOf("#", intIndex4)))));
                float  ph =   Float.valueOf(str.substring(intIndex4 + 4, str.indexOf("#", intIndex4)));


            }





            int intIndex5 = smsg.indexOf("$temp_max:");
            if (intIndex5 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewTempMax);
                textView.setText(str.substring(intIndex5 + 10, str.indexOf("#", intIndex5)));
            }

            int intIndex6 = smsg.indexOf("$temp_min:");
            if (intIndex6 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewTempMin);
                textView.setText(str.substring(intIndex6 + 10, str.indexOf("#", intIndex6)));
            }

            int intIndex7 = smsg.indexOf("$humi_max:");
            if (intIndex7 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewHumiMax);
                textView.setText(str.substring(intIndex7 + 10, str.indexOf("#", intIndex7)));
            }

            int intIndex8 = smsg.indexOf("$humi_min:");
            if (intIndex8 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewHumiMin);
                textView.setText(str.substring(intIndex8 + 10, str.indexOf("#", intIndex8)));
            }

            int intIndex9 = smsg.indexOf("$coo_max:");
            if (intIndex9 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewCO2Max);
                textView.setText(str.substring(intIndex9 + 9, str.indexOf("#", intIndex9)));
            }

            int intIndex10 = smsg.indexOf("$coo_min:");
            if (intIndex10 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewCO2Min);
                textView.setText(str.substring(intIndex10 + 9, str.indexOf("#", intIndex10)));
            }

            int intIndex11 = smsg.indexOf("$ph_max:");
            if (intIndex11 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewPhMax);
                textView.setText(str.substring(intIndex11 + 8, str.indexOf("#", intIndex11)));
            }

            int intIndex12 = smsg.indexOf("$ph_min:");
            if (intIndex12 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewPhMin);
                textView.setText(str.substring(intIndex12 + 8, str.indexOf("#", intIndex12)));
            }

            int intIndex13 = smsg.indexOf("$vib:");
            if (intIndex13 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewVib);
                textView.setText(str.substring(intIndex13 + 5, str.indexOf("#", intIndex13)));
            }

            int intIndex14 = smsg.indexOf("$lon:");
            if (intIndex14 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewJD);
                textView.setText(str.substring(intIndex14 + 5, str.indexOf("#", intIndex14)));
            }

            int intIndex15 = smsg.indexOf("$lati:");
            if (intIndex15 != -1) {
                String str = smsg;
                TextView textView = findViewById(R.id.textViewWD);
                textView.setText(str.substring(intIndex15 + 6, str.indexOf("#", intIndex15)));
            }

            smsg = "";
            // inTextView.setText(smsg);   //显示数据
            // scrollView.scrollTo(0, inTextView.getMeasuredHeight()); //跳至数据最后一页
        }
    };

    //关闭程序掉用处理部分
    public void onDestroy() {
        super.onDestroy();
        if (clientSocket != null) {  //关闭连接socket

            try {
                clientSocket.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        // 停止数据更新，避免内存泄漏
        if (handler2 != null && dataUpdateRunnable != null) {
            handler2.removeCallbacks(dataUpdateRunnable);
        }


    }

    public void onSendButtonClicked(View view) {
        if (clientSocket == null || clientPrintWriter == null) {
            Toast.makeText(this, "请先连接", Toast.LENGTH_SHORT).show();
            return;
        }

        TextView edit0 = findViewById(R.id.setTempMax);
        TextView edit1 = findViewById(R.id.setTempMin);
        TextView edit2 = findViewById(R.id.setHumiMax);
        TextView edit3 = findViewById(R.id.setHumiMin);
        TextView edit4 = findViewById(R.id.setCO2Max);
        TextView edit5 = findViewById(R.id.setCO2Min);
        TextView edit6 = findViewById(R.id.setPhMax);
        TextView edit7 = findViewById(R.id.setPhMin);

        if (edit0.getText().length() == 0) {
            Toast.makeText(this, "请先输入温度上限", Toast.LENGTH_SHORT).show();
            return;
        }
        if (edit1.getText().length() == 0) {
            Toast.makeText(this, "请先输入温度下限", Toast.LENGTH_SHORT).show();
            return;
        }
        if (edit2.getText().length() == 0) {
            Toast.makeText(this, "请先输入湿度上限", Toast.LENGTH_SHORT).show();
            return;
        }
        if (edit3.getText().length() == 0) {
            Toast.makeText(this, "请先输入湿度下限", Toast.LENGTH_SHORT).show();
            return;
        }
        if (edit4.getText().length() == 0) {
            Toast.makeText(this, "请先输入CO2上限", Toast.LENGTH_SHORT).show();
            return;
        }
        if (edit5.getText().length() == 0) {
            Toast.makeText(this, "请先输入CO2下限", Toast.LENGTH_SHORT).show();
            return;
        }
        if (edit6.getText().length() == 0) {
            Toast.makeText(this, "请先输入PH上限", Toast.LENGTH_SHORT).show();
            return;
        }
        if (edit7.getText().length() == 0) {
            Toast.makeText(this, "请先输入PH下限", Toast.LENGTH_SHORT).show();
            return;
        }

        final String str1 = edit0.getText().toString();
        final String str2 = edit1.getText().toString();
        final String str3 = edit2.getText().toString();
        final String str4 = edit3.getText().toString();
        final String str5 = edit4.getText().toString();
        final String str6 = edit5.getText().toString();
        final String str7 = edit6.getText().toString();
        final String str8 = edit7.getText().toString();

        new Thread(new Runnable() {
            @Override
            public void run() {
                clientPrintWriter.println("temp_max:" + str1 + "," + "temp_min:" + str2 + "," + "humi_max:" + str3 + "," + "humi_min:" + str4 + "," + "coo_max:" + str5 + "," + "coo_min:" + str6 + "," + "ph_max:" + str7 + "," + "ph_min:" + str8 + "\r\n");
                clientPrintWriter.flush();
            }
        }).start();
    }


}
