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
import com.foodconnect.app.activities.ImpactDashboardActivity;
import com.foodconnect.app.databinding.FragmentNgoPickupsBinding;
import com.foodconnect.app.utils.DialogUtil;
import com.google.android.material.tabs.TabLayoutMediator;

/**
 * Container fragment hosting Active Pickups and Pickup History tabs for NGOs.
 */
public class NgoPickupsFragment extends Fragment {

    private FragmentNgoPickupsBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentNgoPickupsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        PickupsPagerAdapter adapter = new PickupsPagerAdapter(this);
        binding.viewPagerPickups.setAdapter(adapter);

        new TabLayoutMediator(binding.tabLayoutPickups, binding.viewPagerPickups, (tab, position) ->
                tab.setText(position == 0 ? R.string.tab_active_pickups : R.string.tab_pickup_history)
        ).attach();

        DialogUtil.setSafeOnClickListener(binding.btnOpenImpactDashboard, v ->
                startActivity(new Intent(requireContext(), ImpactDashboardActivity.class)));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private static class PickupsPagerAdapter extends FragmentStateAdapter {

        PickupsPagerAdapter(@NonNull Fragment fragment) {
            super(fragment);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            return NgoPickupListFragment.newInstance(
                    position == 0 ? NgoPickupListFragment.MODE_ACTIVE : NgoPickupListFragment.MODE_HISTORY
            );
        }

        @Override
        public int getItemCount() {
            return 2;
        }
    }
}
