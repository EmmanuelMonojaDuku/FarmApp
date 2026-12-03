package com.example.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BirdType
import com.example.data.model.FarmEntity
import com.example.data.model.FarmType
import com.example.data.model.UserEntity
import com.example.data.repository.AuthRepository
import com.example.data.repository.FarmRepository
import com.example.data.repository.PoultryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val currentStep: Int = 1,
    val totalSteps: Int = 4,
    val farmerName: String = "",
    val farmName: String = "Shamba Poultry Farm",
    val district: String = "Wakiso",
    val specificLocation: String = "Matugga, Wakiso District",
    val farmType: FarmType = FarmType.LAYER,
    val poultryType: BirdType = BirdType.LAYERS,
    val approximateBirds: String = "500",
    val productionGoal: String = "Commercial Egg & Meat Production",
    val currency: String = "UGX",
    val initialBreedId: String = "breed_isa_brown",
    val initialBreedName: String = "ISA Brown",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class OnboardingViewModel(
    private val farmRepository: FarmRepository,
    private val authRepository: AuthRepository,
    private val poultryRepository: PoultryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun initFarmer(user: UserEntity) {
        _uiState.value = OnboardingUiState(
            farmerName = user.fullName,
            farmName = if (user.fullName.isNotBlank()) "${user.fullName}'s Poultry Farm" else "Shamba Poultry Farm"
        )
    }

    fun nextStep() {
        if (_uiState.value.currentStep < _uiState.value.totalSteps) {
            _uiState.value = _uiState.value.copy(currentStep = _uiState.value.currentStep + 1)
        }
    }

    fun prevStep() {
        if (_uiState.value.currentStep > 1) {
            _uiState.value = _uiState.value.copy(currentStep = _uiState.value.currentStep - 1)
        }
    }

    fun updateFarmName(name: String) { _uiState.value = _uiState.value.copy(farmName = name) }
    fun updateDistrict(district: String) { _uiState.value = _uiState.value.copy(district = district) }
    fun updateLocation(loc: String) { _uiState.value = _uiState.value.copy(specificLocation = loc) }
    fun updateFarmType(type: FarmType) {
        val mappedBird = when (type) {
            FarmType.LAYER -> BirdType.LAYERS
            FarmType.BROILER -> BirdType.BROILERS
            FarmType.INDIGENOUS -> BirdType.KIENYEJI
            else -> BirdType.KUROILERS
        }
        _uiState.value = _uiState.value.copy(farmType = type, poultryType = mappedBird)
    }
    fun updateApproximateBirds(count: String) { _uiState.value = _uiState.value.copy(approximateBirds = count) }
    fun updateProductionGoal(goal: String) { _uiState.value = _uiState.value.copy(productionGoal = goal) }
    fun updateCurrency(curr: String) { _uiState.value = _uiState.value.copy(currency = curr) }
    fun updateInitialBreed(breedId: String, breedName: String) {
        _uiState.value = _uiState.value.copy(initialBreedId = breedId, initialBreedName = breedName)
    }

    fun completeOnboarding(currentUser: UserEntity, onComplete: (FarmEntity) -> Unit) {
        val state = _uiState.value
        _uiState.value = state.copy(isLoading = true, errorMessage = null)

        viewModelScope.launch {
            try {
                val birdCount = state.approximateBirds.toIntOrNull() ?: 200
                val createdFarm = farmRepository.createFarm(
                    ownerUserId = currentUser.id,
                    name = state.farmName.ifBlank { "My Poultry Farm" },
                    location = state.specificLocation.ifBlank { "${state.district}, Uganda" },
                    district = state.district,
                    farmType = state.farmType,
                    primaryPoultryType = state.poultryType,
                    approximateBirds = birdCount,
                    productionGoal = state.productionGoal,
                    currency = state.currency
                )

                if (birdCount > 0) {
                    poultryRepository.createBatch(
                        farmId = createdFarm.id,
                        batchName = "${state.initialBreedName} Batch 1",
                        breedId = state.initialBreedId,
                        breedName = state.initialBreedName,
                        birdType = state.poultryType,
                        quantity = birdCount,
                        acquisitionDate = System.currentTimeMillis(),
                        ageInWeeks = 1,
                        housingLocation = "Main Poultry House",
                        costPerBird = when (state.currency) {
                            "UGX" -> 3500.0
                            "KES" -> 120.0
                            "TZS" -> 2500.0
                            else -> 1.0
                        },
                        supplier = "Certified Hatchery",
                        notes = "Initial starter flock from ShambaHub onboarding"
                    )
                }

                authRepository.updateUserActiveFarm(currentUser.id, createdFarm.id)
                _uiState.value = _uiState.value.copy(isLoading = false)
                onComplete(createdFarm)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Failed to set up farm"
                )
            }
        }
    }
}
