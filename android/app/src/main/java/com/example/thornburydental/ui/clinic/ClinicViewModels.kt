package com.example.thornburydental.ui.clinic

import androidx.lifecycle.ViewModel
import com.example.thornburydental.data.Appointment
import com.example.thornburydental.data.AuthRepository
import com.example.thornburydental.data.DentalRepository
import com.example.thornburydental.data.Patient
import com.example.thornburydental.data.User
import kotlinx.coroutines.flow.StateFlow

class TodayQueueViewModel : ViewModel() {
    val appointments: StateFlow<List<Appointment>> = DentalRepository.appointments
    val currentUser: StateFlow<User?> = AuthRepository.currentUser

    fun markAppointmentCompleted(appointmentId: String) {
        DentalRepository.updateAppointmentStatus(appointmentId, "completed")
    }

    fun cancelAppointment(appointmentId: String) {
        DentalRepository.updateAppointmentStatus(appointmentId, "cancelled")
    }
}

class PatientRosterViewModel : ViewModel() {
    val patients: StateFlow<List<Patient>> = DentalRepository.patients
    val appointments: StateFlow<List<Appointment>> = DentalRepository.appointments
}

class ScheduleViewModel : ViewModel() {
    val appointments: StateFlow<List<Appointment>> = DentalRepository.appointments
    val patients: StateFlow<List<Patient>> = DentalRepository.patients

    fun swapAppointmentTimes(draggedId: String, targetId: String): Boolean {
        return DentalRepository.swapAppointmentTimes(draggedId, targetId)
    }

    fun markAppointmentCompleted(appointmentId: String) {
        DentalRepository.updateAppointmentStatus(appointmentId, "completed")
    }

    fun cancelAppointment(appointmentId: String) {
        DentalRepository.updateAppointmentStatus(appointmentId, "cancelled")
    }
}
