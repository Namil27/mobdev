package com.example.calculator

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var tvResult: TextView

    // Переменные для логики
    private var currentInput: String = "" // То, что сейчас на экране (весь пример)
    private var firstOperand: Double = 0.0
    private var pendingOperation: String = "" // Операция, которую нужно выполнить
    private var isNewOp: Boolean = false // Флаг, что нажали операцию и ждем второе число

    companion object {
        const val KEY_INPUT = "currentInput"
        const val KEY_FIRST_OPERAND = "firstOperand"
        const val KEY_PENDING_OP = "pendingOperation"
        const val KEY_IS_NEW = "isNewOp"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvResult = findViewById(R.id.tvResult)

        // Восстановление состояния
        if (savedInstanceState != null) {
            currentInput = savedInstanceState.getString(KEY_INPUT, "")
            firstOperand = savedInstanceState.getDouble(KEY_FIRST_OPERAND, 0.0)
            pendingOperation = savedInstanceState.getString(KEY_PENDING_OP, "")
            isNewOp = savedInstanceState.getBoolean(KEY_IS_NEW, false)
            tvResult.text = currentInput.ifEmpty { "0" }
        }

        // Цифры и точка
        val numberIds = listOf(
            R.id.btn0, R.id.btn1, R.id.btn2, R.id.btn3, R.id.btn4,
            R.id.btn5, R.id.btn6, R.id.btn7, R.id.btn8, R.id.btn9, R.id.btnDot
        )
        for (id in numberIds) {
            findViewById<View>(id).setOnClickListener { onNumberClick(it) }
        }

        // Операции (+, -, *, /)
        val opIds = listOf(R.id.btnPlus, R.id.btnMinus, R.id.btnMultiply, R.id.btnDivide)
        for (id in opIds) {
            findViewById<View>(id).setOnClickListener { onOperationClick(it) }
        }

        // Равно и Очистка
        findViewById<View>(R.id.btnEquals).setOnClickListener { onEqualClick() }
        findViewById<View>(R.id.btnClear).setOnClickListener { onClearClick() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_INPUT, currentInput)
        outState.putDouble(KEY_FIRST_OPERAND, firstOperand)
        outState.putString(KEY_PENDING_OP, pendingOperation)
        outState.putBoolean(KEY_IS_NEW, isNewOp)
    }

    // Нажатие цифр
    private fun onNumberClick(view: View) {
        val digit = (view as TextView).text.toString()

        // Если начали вводить новое число после операции, добавляем к строке
        if (isNewOp) {
            // Если нажали точку сразу после операции, добавляем "0."
            if (digit == ".") {
                currentInput += " 0."
            } else {
                currentInput += " $digit"
            }
            isNewOp = false
        } else {
            // Иначе просто пишем в конец
            // Защита от двух точек в текущем числе
            if (digit == ".") {
                // Простой чек: если последняя часть строки уже содержит точку, игнор
                val parts = currentInput.split(" ", "+", "-", "*", "/")
                val lastPart = parts.lastOrNull() ?: ""
                if (lastPart.contains(".")) return

                if (currentInput.isEmpty()) currentInput = "0"
            }

            // Если на экране только "0", заменяем (только если это самое первое число)
            if (currentInput == "0" && digit != ".") {
                currentInput = digit
            } else {
                currentInput += digit
            }
        }

        tvResult.text = currentInput
    }

    // Нажатие операций
    private fun onOperationClick(view: View) {
        val op = (view as TextView).text.toString()

        // Если уже есть набранное выражение и нажали новую операцию -> считаем промежуточный итог
        if (pendingOperation.isNotEmpty() && !isNewOp) {
            calculateIntermediate()
        } else {
            // Иначе запоминаем первое число
            try {
                firstOperand = currentInput.toDouble()
            } catch (e: Exception) {
                firstOperand = 0.0
            }
        }

        // Добавляем операцию к строке
        currentInput = "${formatNumber(firstOperand)} $op"
        pendingOperation = op
        isNewOp = true

        tvResult.text = currentInput
    }

    // Нажатие "Равно"
    private fun onEqualClick() {
        if (pendingOperation.isEmpty()) return

        // Парсим второе число из текущей строки
        // Строка имеет вид "12 + 1", нам нужно достать "1"
        val parts = currentInput.split(" ")
        var secondOperand = 0.0

        // Второе число - это последний элемент списка (если формат "12 + 1")
        if (parts.size >= 3) {
            try {
                secondOperand = parts.last().toDouble()
            } catch (e: Exception) { return }
        } else {
            return
        }

        // --- ПАСХАЛКА ---
        if (firstOperand == 1488.0 && pendingOperation == "+" && secondOperand == 666.0) {
            tvResult.text = "ZOVZOVZOV"
            resetCalculator()
            return
        }
        // ----------------

        // Считаем
        var result = 0.0
        try {
            when (pendingOperation) {
                "+" -> result = firstOperand + secondOperand
                "-" -> result = firstOperand - secondOperand
                "*" -> result = firstOperand * secondOperand
                "/" -> {
                    if (secondOperand == 0.0) {
                        tvResult.text = "Ошибка"
                        resetCalculator()
                        return
                    }
                    result = firstOperand / secondOperand
                }
            }
        } catch (e: Exception) {
            tvResult.text = "Ошибка"
            resetCalculator()
            return
        }

        tvResult.text = formatNumber(result)

        // Сбрасываем состояние для нового ввода
        resetCalculator()
        // Сохраняем результат как начало нового выражения (если нажмут операцию дальше)
        currentInput = formatNumber(result)
        firstOperand = result
    }

    private fun onClearClick() {
        resetCalculator()
        tvResult.text = "0"
    }

    private fun resetCalculator() {
        currentInput = ""
        firstOperand = 0.0
        pendingOperation = ""
        isNewOp = false
    }

    // Промежуточный расчет (когда 1 + 1 нажали +)
    private fun calculateIntermediate() {
        val parts = currentInput.split(" ")
        var secondOperand = 0.0
        if (parts.size >= 3) {
            try {
                secondOperand = parts.last().toDouble()
            } catch (e: Exception) { return }
        } else {
            return
        }

        var result = 0.0
        when (pendingOperation) {
            "+" -> result = firstOperand + secondOperand
            "-" -> result = firstOperand - secondOperand
            "*" -> result = firstOperand * secondOperand
            "/" -> {
                if (secondOperand != 0.0) result = firstOperand / secondOperand
                else result = 0.0
            }
        }
        firstOperand = result
    }

    // Убираем .0 у целых чисел
    private fun formatNumber(n: Double): String {
        return if (n % 1 == 0.0) {
            n.toInt().toString()
        } else {
            String.format(Locale.US, "%.2f", n) // 2 знака после запятой
        }
    }
}