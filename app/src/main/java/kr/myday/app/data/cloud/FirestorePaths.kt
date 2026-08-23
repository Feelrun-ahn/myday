package kr.myday.app.data.cloud

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore

internal fun FirebaseFirestore.user(uid: String): DocumentReference =
    collection("users").document(uid)

internal fun FirebaseFirestore.todos(uid: String): CollectionReference =
    user(uid).collection("todos")

internal fun FirebaseFirestore.routines(uid: String): CollectionReference =
    user(uid).collection("routines")

internal fun FirebaseFirestore.routineLogs(uid: String): CollectionReference =
    user(uid).collection("routineLogs")

internal fun FirebaseFirestore.academies(uid: String): CollectionReference =
    user(uid).collection("academies")
