package com.foodconnect.app.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.foodconnect.app.R;
import com.foodconnect.app.activities.AddEditDonationActivity;
import com.foodconnect.app.databinding.FragmentDonorDonationsBinding;
import com.foodconnect.app.utils.DialogUtil;
import com.google.android.material.tabs.TabLayoutMediator;

/**
 * Container fragment for Donor's Active, Completed, and Expired donation tabs plus Add Donation FAB.
 */
public class DonorDonationsFragment extends Fragment {

    private FragmentDonorDonationsBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDonorDonationsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        DonationsPagerAdapter pagerAdapter = new DonationsPagerAdapter(this);
        binding.viewPagerDonations.setAdapter(pagerAdapter);

        new TabLayoutMediator(binding.tabLayoutDonations, binding.viewPagerDonations, (tab, position) -> {
            switch (position) {
                case 0:
                    tab.setText(R.string.tab_active);
                    break;
                case 1:
                    tab.setText(R.string.tab_completed);
                    break;
                case 2:
                default:
                    tab.setText(R.string.tab_expired);
                    break;
            }
        }).attach();

        DialogUtil.setSafeOnClickListener(binding.fabAddDonation, v ->
                startActivity(new Intent(requireContext(), AddEditDonationActivity.class)));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private static class DonationsPagerAdapter extends FragmentStateAdapter {

        DonationsPagerAdapter(@NonNull Fragment fragment) {
            super(fragment);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            switch (position) {
                case 0:
                    return DonorDonationListFragment.newInstance(DonorDonationListFragment.MODE_ACTIVE);
                case 1:
                    return DonorDonationListFragment.newInstance(DonorDonationListFragment.MODE_COMPLETED);
                case 2:
                default:
                    return DonorDonationListFragment.newInstance(DonorDonationListFragment.MODE_EXPIRED);
            }
        }

        @Override
        public int getItemCount() {
            return 3;
        }
    }
}
