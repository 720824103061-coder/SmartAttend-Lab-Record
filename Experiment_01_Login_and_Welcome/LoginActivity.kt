package com.smartcampus.smartattend.ui.login

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.smartcampus.smartattend.R
import com.smartcampus.smartattend.data.local.SessionManager
import com.smartcampus.smartattend.data.model.AuthResult
import com.smartcampus.smartattend.data.model.LoginRequest
import com.smartcampus.smartattend.data.model.UserRole
import com.smartcampus.smartattend.data.repository.AuthRepository
import com.smartcampus.smartattend.databinding.ActivityLoginBinding
import com.smartcampus.smartattend.ui.home.RoleHomePreviewActivity

/**
 * Week 1 Module: Role-based Smart Campus Login Page for SmartAttend.
 * Supports Student, Faculty, and Admin sign-in with local Demo Mode and Week 2 MySQL REST API hook.
 */
class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var sessionManager: SessionManager
    private val authRepository = AuthRepository()

    private var selectedRole: UserRole = UserRole.STUDENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sessionManager = SessionManager(this)

        if (sessionManager.getActiveSession() != null) {
            navigateToHome()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        restoreRememberedState()
        setupRoleSelector()
        setupInputListeners()
        setupActionButtons()
    }

    private fun restoreRememberedState() {
        val rememberMe = sessionManager.isRememberMeEnabled()
        binding.cbRememberMe.isChecked = rememberMe

        if (rememberMe) {
            selectedRole = sessionManager.getSavedRole()
            binding.etCampusId.setText(sessionManager.getSavedCampusId())
        }

        val buttonId = when (selectedRole) {
            UserRole.STUDENT -> R.id.btnRoleStudent
            UserRole.FACULTY -> R.id.btnRoleFaculty
            UserRole.ADMIN -> R.id.btnRoleAdmin
        }
        binding.roleToggleGroup.check(buttonId)
        updateRoleUi(selectedRole)
    }

    private fun setupRoleSelector() {
        binding.roleToggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val role = when (checkedId) {
                R.id.btnRoleFaculty -> UserRole.FACULTY
                R.id.btnRoleAdmin -> UserRole.ADMIN
                else -> UserRole.STUDENT
            }
            selectedRole = role
            updateRoleUi(role)
        }
    }

    private fun updateRoleUi(role: UserRole) {
        binding.tilCampusId.hint = getString(role.idHintRes)
        binding.tilCampusId.error = null
    }

    private fun setupInputListeners() {
        binding.etCampusId.doAfterTextChanged {
            binding.tilCampusId.error = null
        }
        binding.etPassword.doAfterTextChanged {
            binding.tilPassword.error = null
        }
        binding.etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptLogin()
                true
            } else {
                false
            }
        }
    }

    private fun setupActionButtons() {
        binding.btnSignIn.setOnClickListener { attemptLogin() }

        binding.chipDemoStudent.setOnClickListener { fillDemoCredentials(UserRole.STUDENT) }
        binding.chipDemoFaculty.setOnClickListener { fillDemoCredentials(UserRole.FACULTY) }
        binding.chipDemoAdmin.setOnClickListener { fillDemoCredentials(UserRole.ADMIN) }

        binding.tvForgotPassword.setOnClickListener { showForgotPasswordDialog() }
        binding.tvNeedHelp.setOnClickListener { showCampusHelpDialog() }
    }

    private fun fillDemoCredentials(role: UserRole) {
        val buttonId = when (role) {
            UserRole.STUDENT -> R.id.btnRoleStudent
            UserRole.FACULTY -> R.id.btnRoleFaculty
            UserRole.ADMIN -> R.id.btnRoleAdmin
        }
        binding.roleToggleGroup.check(buttonId)
        selectedRole = role
        updateRoleUi(role)

        binding.etCampusId.setText(role.demoId)
        binding.etPassword.setText(role.demoPassword)
        binding.tilCampusId.error = null
        binding.tilPassword.error = null
    }

    private fun attemptLogin() {
        val campusId = binding.etCampusId.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString().orEmpty()

        if (!validateInputs(campusId, password)) return

        setLoadingState(true)
        val request = LoginRequest(
            campusId = campusId,
            password = password,
            role = selectedRole,
            deviceInfo = "${Build.MANUFACTURER} ${Build.MODEL}"
        )

        authRepository.authenticate(
            request = request,
            useDemoMode = binding.switchDemoMode.isChecked
        ) { result ->
            setLoadingState(false)
            when (result) {
                is AuthResult.Success -> {
                    sessionManager.saveRememberedLogin(
                        rememberMe = binding.cbRememberMe.isChecked,
                        campusId = campusId,
                        role = selectedRole
                    )
                    sessionManager.saveSession(result.session)
                    navigateToHome()
                }
                is AuthResult.Error -> {
                    Snackbar.make(binding.root, result.message, Snackbar.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun validateInputs(campusId: String, password: String): Boolean {
        var isValid = true

        if (campusId.isEmpty()) {
            binding.tilCampusId.error = getString(R.string.error_empty_id)
            isValid = false
        } else if (campusId.contains("@") && !Patterns.EMAIL_ADDRESS.matcher(campusId).matches()) {
            binding.tilCampusId.error = getString(R.string.error_invalid_id)
            isValid = false
        } else if (campusId.length < 4) {
            binding.tilCampusId.error = getString(R.string.error_invalid_id)
            isValid = false
        }

        if (password.isEmpty()) {
            binding.tilPassword.error = getString(R.string.error_empty_password)
            isValid = false
        } else if (password.length < 6) {
            binding.tilPassword.error = getString(R.string.error_short_password)
            isValid = false
        }

        return isValid
    }

    private fun setLoadingState(loading: Boolean) {
        binding.btnSignIn.isEnabled = !loading
        binding.btnSignIn.text = if (loading) "" else getString(R.string.sign_in)
        binding.progressLogin.visibility = if (loading) View.VISIBLE else View.GONE
        binding.etCampusId.isEnabled = !loading
        binding.etPassword.isEnabled = !loading
    }

    private fun showForgotPasswordDialog() {
        val input = TextInputEditText(this).apply {
            hint = getString(selectedRole.idHintRes)
            setText(binding.etCampusId.text?.toString().orEmpty())
            setPadding(48, 32, 48, 24)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.forgot_dialog_title)
            .setMessage(R.string.forgot_dialog_message)
            .setView(input)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton("Request Reset") { _, _ ->
                val enteredId = input.text?.toString()?.trim().orEmpty()
                if (enteredId.isEmpty()) {
                    Snackbar.make(binding.root, "Please enter a Campus ID or email to request a reset.", Snackbar.LENGTH_LONG).show()
                } else {
                    authRepository.requestPasswordReset(
                        campusId = enteredId,
                        useDemoMode = binding.switchDemoMode.isChecked
                    ) { _, message ->
                        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
                    }
                }
            }
            .show()
    }

    private fun showCampusHelpDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.help_dialog_title)
            .setMessage(R.string.help_dialog_message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun navigateToHome() {
        startActivity(Intent(this, RoleHomePreviewActivity::class.java))
        finish()
    }
}
