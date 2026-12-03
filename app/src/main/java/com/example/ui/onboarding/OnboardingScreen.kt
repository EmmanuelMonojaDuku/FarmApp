package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.FarmEntity
import com.example.data.model.FarmType
import com.example.data.model.UserEntity
import com.example.ui.theme.*

val ugandanDistricts = listOf(
    "Wakiso", "Kampala", "Mukono", "Luwero", "Mbarara", "Jinja",
    "Masaka", "Gulu", "Mbale", "Soroti", "Arua", "Fort Portal",
    "Hoima", "Tororo", "Iganga", "Kayunga", "Mityana", "Nairobi (KE)",
    "Arusha (TZ)", "Other"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    currentUser: UserEntity,
    canCancel: Boolean = false,
    onCancel: () -> Unit = {},
    onOnboardingFinished: (FarmEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    LaunchedEffect(currentUser.id) {
        viewModel.initFarmer(currentUser)
    }

    BackHandler(enabled = state.currentStep > 1 || canCancel) {
        if (state.currentStep > 1) {
            viewModel.prevStep()
        } else if (canCancel) {
            onCancel()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Farm Setup",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            "Step ${state.currentStep} of ${state.totalSteps}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    if (state.currentStep > 1 || canCancel) {
                        IconButton(onClick = {
                            if (state.currentStep > 1) viewModel.prevStep() else onCancel()
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (state.currentStep in 2..3) {
                        TextButton(
                            onClick = { viewModel.completeOnboarding(currentUser, onOnboardingFinished) },
                            modifier = Modifier.testTag("skip_optional_button")
                        ) {
                            Text("Skip Optional", color = ShambaGreen800, fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.currentStep > 1) {
                        OutlinedButton(
                            onClick = { viewModel.prevStep() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("onboarding_prev_button")
                        ) {
                            Text("Back")
                        }
                    } else if (canCancel) {
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Cancel")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Button(
                        onClick = {
                            if (state.currentStep == state.totalSteps) {
                                viewModel.completeOnboarding(currentUser, onOnboardingFinished)
                            } else {
                                viewModel.nextStep()
                            }
                        },
                        enabled = !state.isLoading && state.farmName.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
                        modifier = Modifier.testTag("onboarding_next_button")
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                        } else {
                            Text(
                                if (state.currentStep == state.totalSteps) "Launch My Farm" else "Continue",
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                if (state.currentStep == state.totalSteps) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(20.dp)
        ) {
            LinearProgressIndicator(
                progress = { state.currentStep.toFloat() / state.totalSteps.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = ShambaGreen700,
                trackColor = ShambaGreen100
            )

            Spacer(modifier = Modifier.height(24.dp))

            AnimatedContent(targetState = state.currentStep, label = "wizard_step") { step ->
                when (step) {
                    1 -> Step1FarmIdentity(state, viewModel)
                    2 -> Step2PoultryTypeAndBreed(state, viewModel)
                    3 -> Step3CapacityAndGoals(state, viewModel)
                    4 -> Step4ReviewAndLaunch(state, currentUser)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Step1FarmIdentity(
    state: OnboardingUiState,
    viewModel: OnboardingViewModel
) {
    var expandedDistrict by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Welcome to ShambaHub!",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Let's set up your poultry farm identity.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(
            value = state.farmName,
            onValueChange = { viewModel.updateFarmName(it) },
            label = { Text("Farm Name *") },
            placeholder = { Text("e.g. Kasangati Poultry Farm") },
            leadingIcon = { Icon(Icons.Default.Agriculture, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("farm_name_input")
        )

        Spacer(modifier = Modifier.height(16.dp))

        ExposedDropdownMenuBox(
            expanded = expandedDistrict,
            onExpandedChange = { expandedDistrict = !expandedDistrict }
        ) {
            OutlinedTextField(
                value = state.district,
                onValueChange = {},
                readOnly = true,
                label = { Text("District / Region (East Africa) *") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDistrict) },
                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .testTag("district_dropdown")
            )

            ExposedDropdownMenu(
                expanded = expandedDistrict,
                onDismissRequest = { expandedDistrict = false }
            ) {
                ugandanDistricts.forEach { dist ->
                    DropdownMenuItem(
                        text = { Text(dist) },
                        onClick = {
                            viewModel.updateDistrict(dist)
                            expandedDistrict = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = state.specificLocation,
            onValueChange = { viewModel.updateLocation(it) },
            label = { Text("Village / Sub-county (Optional)") },
            placeholder = { Text("e.g. Matugga Town, off Gulu Highway") },
            leadingIcon = { Icon(Icons.Default.Place, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("location_input")
        )
    }
}

@Composable
private fun Step2PoultryTypeAndBreed(
    state: OnboardingUiState,
    viewModel: OnboardingViewModel
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Farm Type & Flock Focus",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Optional: select your farm operation model or skip to launch.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text("Select Farm Operation Model:", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(8.dp))

        val farmTypes = listOf(
            FarmType.LAYER to "Layers (Table Egg Production)",
            FarmType.BROILER to "Broilers (Fast Meat Supply)",
            FarmType.MIXED to "Mixed Poultry (Eggs & Meat)",
            FarmType.INDIGENOUS to "Indigenous / Local Chicken (Kienyeji)",
            FarmType.BREEDER to "Breeder Farm (Hatching Eggs & Chicks)",
            FarmType.OTHER to "Other Poultry Operation"
        )

        farmTypes.forEach { (type, desc) ->
            val isSelected = state.farmType == type
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) ShambaGreen100 else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                border = if (isSelected) CardDefaults.outlinedCardBorder().copy(brush = SolidColor(ShambaGreen800)) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable { viewModel.updateFarmType(type) }
                    .testTag("farm_type_card_${type.name}")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = { viewModel.updateFarmType(type) }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = desc,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) ShambaGreen900 else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text("Select Initial Breed:", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(8.dp))

        val breeds = listOf(
            Triple("breed_isa_brown", "ISA Brown", "Commercial Layer (High Egg Count)"),
            Triple("breed_kuroiler", "Kuroiler", "Hardy Dual Purpose (Uganda Favorite)"),
            Triple("breed_sasso", "Sasso", "Colored Rustic Dual Purpose"),
            Triple("breed_cobb_500", "Cobb 500", "Fast Growth Commercial Broiler"),
            Triple("breed_rainbow_rooster", "Rainbow Rooster", "Multi-colored Resilient Bird"),
            Triple("breed_local_kienyeji", "Local / Kienyeji", "Organic Indigenous East African")
        )

        breeds.forEach { (id, name, sub) ->
            val isSelected = state.initialBreedId == id
            FilterChip(
                selected = isSelected,
                onClick = { viewModel.updateInitialBreed(id, name) },
                label = {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(name, fontWeight = FontWeight.Bold)
                        Text(sub, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .testTag("breed_chip_$id")
            )
        }
    }
}

@Composable
private fun Step3CapacityAndGoals(
    state: OnboardingUiState,
    viewModel: OnboardingViewModel
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Flock Size & Currency",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Optional: set your starter bird count and financial currency.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(
            value = state.approximateBirds,
            onValueChange = { viewModel.updateApproximateBirds(it) },
            label = { Text("Initial Flock Size (Number of Birds)") },
            placeholder = { Text("e.g. 500") },
            leadingIcon = { Icon(Icons.Default.Group, contentDescription = null) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("flock_size_input")
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = state.productionGoal,
            onValueChange = { viewModel.updateProductionGoal(it) },
            label = { Text("Main Farm Production Goal") },
            placeholder = { Text("e.g. Supplying eggs to local markets & bakeries") },
            leadingIcon = { Icon(Icons.Default.TrackChanges, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("production_goal_input")
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text("Farm Financial Currency:", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(8.dp))

        val currencies = listOf("UGX", "KES", "TZS", "USD")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            currencies.forEach { code ->
                val isSelected = state.currency == code
                FilterChip(
                    selected = isSelected,
                    onClick = { viewModel.updateCurrency(code) },
                    label = { Text(code, fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("currency_chip_$code")
                )
            }
        }
    }
}

@Composable
private fun Step4ReviewAndLaunch(
    state: OnboardingUiState,
    currentUser: UserEntity
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Review Farm Profile",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Everything is ready to launch your poultry digital register!",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                ReviewRow("Farmer / Owner", currentUser.fullName)
                ReviewRow("Farm Name", state.farmName)
                ReviewRow("Location", state.district)
                ReviewRow("Operation Type", state.farmType.name)
                ReviewRow("Starter Breed", state.initialBreedName)
                ReviewRow("Initial Birds", "${state.approximateBirds} birds")
                ReviewRow("Currency", state.currency)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ShambaGreen100,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ShambaGreen800)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Offline-first enabled. You can log birds, feed, and health records even with poor internet.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = ShambaGreen900
                )
            }
        }
    }
}

@Composable
private fun ReviewRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
    }
}
