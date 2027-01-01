package com.hhp227.yu_minigroup.activity;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.databinding.DataBindingUtil;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.hhp227.yu_minigroup.R;
import com.hhp227.yu_minigroup.databinding.ActivityCreateScheduleBinding;
import com.hhp227.yu_minigroup.handler.OnActivityCreateScheduleEventListener;
import com.hhp227.yu_minigroup.helper.InjectorUtils;
import com.hhp227.yu_minigroup.viewmodel.CreateScheduleViewModel;

import java.util.Calendar;

public class CreateScheduleActivity extends AppCompatActivity implements OnActivityCreateScheduleEventListener {
    private ActivityCreateScheduleBinding mBinding;

    private CreateScheduleViewModel mViewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mBinding = DataBindingUtil.setContentView(this, R.layout.activity_create_schedule);
        mViewModel = new ViewModelProvider(this, InjectorUtils.provideViewModelFactory()).get(CreateScheduleViewModel.class);

        mBinding.setViewModel(mViewModel);
        mBinding.setHandler(this);
        mBinding.setLifecycleOwner(this);
        setSupportActionBar(mBinding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(R.string.create_schedule);
        }
        observeViewModelData();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mBinding = null;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.write, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        } else if (item.getItemId() == R.id.action_send) {
            mViewModel.actionSend();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onStartDateClick(View view) {
        showDatePicker(true);
    }

    @Override
    public void onEndDateClick(View view) {
        showDatePicker(false);
    }

    private void observeViewModelData() {
        mViewModel.getMessage().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                Snackbar.make(mBinding.getRoot(), message, Snackbar.LENGTH_LONG).show();
            }
        });
        mViewModel.getResult().observe(this, startDate -> {
            if (startDate != null) {
                Intent intent = new Intent();

                intent.putExtra("start_date", startDate);
                setResult(RESULT_OK, intent);
                finish();
            }
        });
    }

    private void showDatePicker(boolean isStartDate) {
        Calendar startDate = getCalendar(mViewModel.getStartDate().getValue());
        Calendar calendar = isStartDate ? startDate : getCalendar(mViewModel.getEndDate().getValue());
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            Calendar selected = Calendar.getInstance();

            selected.clear();
            selected.set(year, month, dayOfMonth);
            if (isStartDate) {
                mViewModel.setStartDate(selected);
            } else {
                mViewModel.setEndDate(selected);
            }
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));

        if (!isStartDate) {
            dialog.getDatePicker().setMinDate(startDate.getTimeInMillis());
        }
        dialog.show();
    }

    // yyyy-MM-dd
    private static Calendar getCalendar(String date) {
        Calendar calendar = Calendar.getInstance();

        if (date != null) {
            calendar.clear();
            calendar.set(Integer.parseInt(date.substring(0, 4)), Integer.parseInt(date.substring(5, 7)) - 1, Integer.parseInt(date.substring(8, 10)));
        }
        return calendar;
    }
}
