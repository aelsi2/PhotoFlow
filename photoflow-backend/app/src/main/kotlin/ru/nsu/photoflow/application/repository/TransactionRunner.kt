package ru.nsu.photoflow.application.repository

interface TransactionRunner {
    fun <T> run(block: () -> T): T
}
