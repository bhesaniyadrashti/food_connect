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
import com.foodconnect.app.activities.ImpactDashboardActivity;
import com.foodconnect.app.databinding.FragmentDonorDonationsBinding;
import com.foodconnect.app.utils.DialogUtil;
import com.google.android.material.tabs.TabLayoutMediator;

/**
 * Container fragment hosting all 7 Donor donation lifecycle sections plus the Add Donation FAB.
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
                    tab.setText(R.string.tab_pending_requests);
                    break;
                case 2:
                    tab.setText(R.string.tab_accepted);
                    break;
                case 3:
                    tab.setText(R.string.tab_partially_accepted);
                    break;
                case 4:
                    tab.setText(R.string.tab_completed);
                    break;
                case 5:
                    tab.setText(R.string.tab_expired);
                    break;
                case 6:
                default:
                    tab.setText(R.string.tab_cancelled);
                    break;
            }
        }).attach();

        DialogUtil.setSafeOnClickListener(binding.fabAddDonation, v ->
                startActivity(new Intent(requireContext(), AddEditDonationActivity.class)));

        DialogUtil.setSafeOnClickListener(binding.btnOpenImpactDashboard, v ->
                startActivity(new Intent(requireContext(), ImpactDashboardActivity.class)));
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
                    return DonorDonationListFragment.newInstance(DonorDonationListFragment.MODE_PENDING_REQUESTS);
                case 2:
                    return DonorDonationListFragment.newInstance(DonorDonationListFragment.MODE_ACCEPTED);
                case 3:
                    return DonorDonationListFragment.newInstance(DonorDonationListFragment.MODE_PARTIALLY_ACCEPTED);
                case 4:
                    return DonorDonationListFragment.newInstance(DonorDonationListFragment.MODE_COMPLETED);
                case 5:
                    return DonorDonationListFragment.newInstance(DonorDonationListFragment.MODE_EXPIRED);
                case 6:
                default:
                    return DonorDonationListFragment.newInstance(DonorDonationListFragment.MODE_CANCELLED);
            }
        }

        @Override
        public int getItemCount() {
            return 7;
        }
    }
}
