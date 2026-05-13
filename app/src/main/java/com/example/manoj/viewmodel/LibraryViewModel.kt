package com.example.manoj.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.manoj.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = LibraryDatabase.getDatabase(application).dao()
    
    // Simple mock auth for testing features without google-services.json
    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    val allBooks: StateFlow<List<BookEntity>> = dao.getAllBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        
    val allStudents: StateFlow<List<StudentEntity>> = dao.getAllStudents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        
    val allTransactions: StateFlow<List<TransactionEntity>> = dao.getAllTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val leaderboard: StateFlow<List<Pair<String, Int>>> = allTransactions
        .map { transactions ->
            transactions.filter { it.returned } // Only count returned/read books
                .groupBy { it.studentName }
                .map { (name, list) -> name to list.sumOf { it.pagesRead } }
                .sortedByDescending { it.second }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        seedDatabase()
    }

    private fun seedDatabase() {
        viewModelScope.launch(Dispatchers.IO) {
            // Check if seeding is needed
            if (dao.getAllBooks().first().isEmpty()) {
                val sampleBooks = listOf(
                    BookEntity(title = "The Great Gatsby", author = "F. Scott Fitzgerald", category = "Literature", coverUrl = "https://covers.openlibrary.org/b/id/8432047-L.jpg", bookCode = "B001", pages = 180),
                    BookEntity(title = "Karvalo (ಕರ್ವಾಲೊ)", author = "K.P. Poornachandra Tejaswi", category = "Kannada", coverUrl = "https://m.media-amazon.com/images/I/51M3v7v7YDL.jpg", bookCode = "B006", pages = 200),
                    BookEntity(title = "A Brief History of Time", author = "Stephen Hawking", category = "Science", coverUrl = "https://covers.openlibrary.org/b/id/10521270-L.jpg", bookCode = "B002", pages = 256),
                    BookEntity(title = "Mookajjiya Kanasugalu", author = "K. Shivaram Karanth", category = "Kannada", coverUrl = "https://m.media-amazon.com/images/I/91M17P-8G0L.jpg", bookCode = "B007", pages = 450),
                    BookEntity(title = "The Hobbit", author = "J.R.R. Tolkien", category = "Story", coverUrl = "https://covers.openlibrary.org/b/id/11140024-L.jpg", bookCode = "B003", pages = 310),
                    BookEntity(title = "Malegalalli Madumagalu", author = "Kuvempu", category = "Kannada", coverUrl = "https://m.media-amazon.com/images/I/51aG0lM6SUL.jpg", bookCode = "B008", pages = 700),
                    BookEntity(title = "Sapiens", author = "Yuval Noah Harari", category = "History", coverUrl = "https://covers.openlibrary.org/b/id/12885445-L.jpg", bookCode = "B004", pages = 443),
                    BookEntity(title = "The Alchemist", author = "Paulo Coelho", category = "Story", coverUrl = "https://covers.openlibrary.org/b/id/10531580-L.jpg", bookCode = "B005", pages = 208)
                )
                sampleBooks.forEach { dao.insertBook(it) }
            }

            if (dao.getAllStudents().first().isEmpty()) {
                val sampleStudents = listOf(
                    StudentEntity(name = "Manoj Kumar", studentId = "ST001", className = "10th A"),
                    StudentEntity(name = "Priya Sharma", studentId = "ST002", className = "10th B"),
                    StudentEntity(name = "Rahul Singh", studentId = "ST003", className = "9th C")
                )
                sampleStudents.forEach { dao.insertStudent(it) }
            }
        }
    }

    fun addBook(title: String, author: String, category: String, code: String, pages: Int = 100) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertBook(BookEntity(
                title = title, 
                author = author, 
                category = category, 
                coverUrl = "", 
                bookCode = code.trim(),
                pages = pages
            ))
        }
    }

    fun addStudent(name: String, studentId: String, className: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertStudent(StudentEntity(name = name, studentId = studentId, className = className))
        }
    }

    fun addReview(bookId: Long, studentName: String, rating: Int, comment: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertReview(ReviewEntity(bookId = bookId, studentName = studentName, rating = rating, comment = comment))
        }
    }
    
    fun getReviews(bookId: Long): Flow<List<ReviewEntity>> = dao.getReviewsForBook(bookId)

    // Mock Authentication
    fun register(email: String, password: String, onResult: (Boolean) -> Unit) {
        // Mock registration: always succeed if not empty
        if (email.isNotEmpty() && password.length >= 6) {
            onResult(true)
        } else {
            onResult(false)
        }
    }

    fun login(email: String, password: String, onResult: (Boolean) -> Unit) {
        // Mock login: allow any email/password for testing
        if (email.isNotEmpty() && password.isNotEmpty()) {
            _isLoggedIn.value = true
            onResult(true)
        } else {
            onResult(false)
        }
    }

    fun logout() {
        _isLoggedIn.value = false
    }

    suspend fun getBookByCode(code: String): BookEntity? {
        return withContext(Dispatchers.IO) {
            dao.getBookByCode(code.trim())
        }
    }

    fun borrowBook(book: BookEntity, studentId: Long, studentName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertTransaction(TransactionEntity(
                bookId = book.id,
                studentId = studentId,
                studentName = studentName,
                bookTitle = book.title,
                borrowDate = System.currentTimeMillis()
            ))
            dao.updateBook(book.copy(isIssued = true))
        }
    }

    fun returnBook(book: BookEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val transaction = dao.getActiveTransactionForBook(book.id)
            if (transaction != null) {
                dao.updateTransaction(transaction.copy(
                    returnDate = System.currentTimeMillis(),
                    returned = true,
                    pagesRead = book.pages
                ))
                dao.updateBook(book.copy(isIssued = false))
            }
        }
    }

    suspend fun processScannedCode(code: String, studentId: Long, studentName: String): Boolean {
        return withContext(Dispatchers.IO) {
            val cleanCode = code.trim()
            val book = dao.getBookByCode(cleanCode)
            if (book == null) {
                Log.e("LibraryVM", "Book not found: $cleanCode")
                return@withContext false
            }

            if (!book.isIssued) {
                // Borrow
                dao.insertTransaction(TransactionEntity(
                    bookId = book.id,
                    studentId = studentId,
                    studentName = studentName,
                    bookTitle = book.title,
                    borrowDate = System.currentTimeMillis()
                ))
                dao.updateBook(book.copy(isIssued = true))
                Log.d("LibraryVM", "Borrowed: ${book.title}")
            } else {
                // Return
                val transaction = dao.getActiveTransactionForBook(book.id)
                if (transaction != null) {
                    dao.updateTransaction(transaction.copy(
                        returnDate = System.currentTimeMillis(), 
                        returned = true,
                        pagesRead = book.pages
                    ))
                    dao.updateBook(book.copy(isIssued = false))
                    Log.d("LibraryVM", "Returned: ${book.title}")
                } else {
                    Log.e("LibraryVM", "No active transaction for book: ${book.title}")
                }
            }
            true
        }
    }
}