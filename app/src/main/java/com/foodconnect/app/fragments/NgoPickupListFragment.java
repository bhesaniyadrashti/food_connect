package com.foodconnect.app.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.foodconnect.app.R;
import com.foodconnect.app.activities.NgoDonationDetailActivity;
import com.foodconnect.app.adapters.NgoDonationAdapter;
import com.foodconnect.app.databinding.FragmentDonationListBinding;
import com.foodconnect.app.models.Donation;
import com.foodconnect.app.utils.Constants;
import com.foodconnect.app.utils.DialogUtil;
import com.foodconnect.app.utils.NetworkUtil;
import com.foodconnect.app.utils.Resource;
import com.foodconnect.app.viewmodels.NgoViewModel;

import java.util.ArrayList;
import java.util.List;

/**
 * Filtered list fragment for NGO's Active Pickups or Pickup History tabs.
 */
public class NgoPickupListFragment extends Fragment {

    public static final String MODE_ACTIVE = "ACTIVE";
    public static final String MODE_HISTORY = "HISTORY";
    private static final String ARG_MODE = "arg_ngo_pickup_mode";

    private FragmentDonationListBinding binding;
    private NgoViewModel ngoViewModel;
    private NgoDonationAdapter adapter;
    private String mode = MODE_ACTIVE;

    public static NgoPickupListFragment newInstance(String mode) {
        NgoPickupListFragment fragment = new NgoPickupListFragment();
        Bundle args = new Bundle();
        args.putString(ARG_MODE, mode);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            mode = getArguments().getString(ARG_MODE, MODE_ACTIVE);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDonationListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ngoViewModel = new ViewModelProvider(requireActivity()).get(NgoViewModel.class);

        adapter = new NgoDonationAdapter(donation -> {
            Intent intent = new Intent(requireContext(), NgoDonationDetailActivity.class);
            intent.putExtra(Constants.EXTRA_DONATION_ID, donation.getId());
            double[] coords = ngoViewModel.getUserLocation();
            intent.putExtra(Constants.EXTRA_LATITUDE, coords[0]);
            intent.putExtra(Constants.EXTRA_LONGITUDE, coords[1]);
            startActivity(intent);
        });

        binding.recyclerDonations.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerDonations.setAdapter(adapter);

        binding.swipeRefresh.setColorSchemeResources(R.color.md_theme_primary);
        binding.swipeRefresh.setOnRefreshListener(() -> {
            if (!NetworkUtil.isNetworkAvailable(requireContext())) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(), getString(R.string.error_no_internet));
                return;
            }
            ngoViewModel.refreshMyPickups();
        });

        observePickups();
    }

    private void observePickups() {
        ngoViewModel.getMyPickups().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status == Resource.Status.LOADING) {
                binding.swipeRefresh.setRefreshing(true);
            } else if (resource.status == Resource.Status.SUCCESS) {
                binding.swipeRefresh.setRefreshing(false);
                double[] coords = ngoViewModel.getUserLocation();
                adapter.setUserLocation(coords[0], coords[1]);

                List<Donation> filtered = filterPickups(resource.data);
                adapter.submitList(filtered);
                binding.layoutEmptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
                if (filtered.isEmpty()) {
                    binding.tvEmptyMessage.setText(MODE_ACTIVE.equals(mode)
                            ? R.string.empty_active_pickups
                            : R.string.empty_pickup_history);
                }
            } else if (resource.status == Resource.Status.ERROR) {
                binding.swipeRefresh.setRefreshing(false);
                DialogUtil.showErrorSnackbar(binding.getRoot(),
                        resource.message != null ? resource.message : getString(R.string.error_generic));
            }
        });
    }

    private List<Donation> filterPickups(List<Donation> all) {
        List<Donation> list = new ArrayList<>();
        if (all == null) {
            return list;
        }
        for (Donation d : all) {
            String status = d.getStatus();
            if (MODE_ACTIVE.equals(mode)) {
                if (Constants.STATUS_ACCEPTED.equals(status)
                        || Constants.STATUS_PICKED_UP.equals(status)) {
                    list.add(d);
                }
            } else {
                if (Constants.STATUS_COMPLETED.equals(status)
                        || Constants.STATUS_CANCELLED.equals(status)
                        || Constants.STATUS_EXPIRED.equals(status)) {
                    list.add(d);
                }
            }
        }
        return list;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
