package com.tobiso.tobisoappnative.model

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import okhttp3.ResponseBody
import retrofit2.http.Streaming
import retrofit2.http.POST
import retrofit2.http.Body

interface ApiService {
    @GET("categories")
    suspend fun getCategories(): List<Category>

    @GET("pages")
    suspend fun getPosts(
        @Query("categoryId") categoryId: Int? = null,
        @Query("gradeId") gradeId: Int? = null
    ): List<Post>

    @GET("pages/links")
    suspend fun getPostLinks(): List<PostLink>

    @GET("pages/{id}")
    suspend fun getPost(
        @Path("id") id: Int,
        @Query("gradeId") gradeId: Int? = null
    ): Post

    @GET("Grades")
    suspend fun getGrades(): List<Grade>

    @GET("Posts/summaries")
    suspend fun getPostSummaries(): List<PostSummaryResponse>

    @GET("Questions/post/{postId}")
    suspend fun getQuestionsByPostId(@Path("postId") postId: Int): List<Question>

    @GET("Questions")
    suspend fun getAllQuestions(): List<Question>

    @GET("posts/links")
    suspend fun getPostsForQuestions(): List<Post>

    /** "Video k článku"; body is empty (204/404) when the post has none. */
    @GET("posts/{id}/video")
    suspend fun getPostVideo(@Path("id") postId: Int): retrofit2.Response<PostVideo>

    @GET("RelatedPosts/by-post/{postId}")
    suspend fun getRelatedPostsByPostId(@Path("postId") postId: Int): List<RelatedPost>

    @GET("RelatedPosts")
    suspend fun getAllRelatedPosts(): List<RelatedPost>

    // Event endpoints
    @GET("Events")
    suspend fun getEvents(): List<Event>

    @GET("Events/{id}")
    suspend fun getEvent(@Path("id") id: Int): Event

    @GET("Events/range")
    suspend fun getEventsInRange(
        @Query("startDate") startDate: String,
        @Query("endDate") endDate: String
    ): List<Event>

    @GET("Events/search")
    suspend fun searchEvents(@Query("query") query: String): List<Event>

    // Addendum endpoints
    @GET("Addendums")
    suspend fun getAddendums(): List<Addendum>

    @GET("Addendums/{id}")
    suspend fun getAddendum(@Path("id") id: Int): Addendum

    // PDF generation
    @Streaming
    @GET("Pdf/generate/post/{id}")
    suspend fun generatePostPdf(@Path("id") id: Int): ResponseBody

    // AI cheat sheet (Tahák) PDF
    @Streaming
    @GET("Pdf/cheatsheet/{id}")
    suspend fun generateCheatSheetPdf(@Path("id") id: Int): ResponseBody

    // Feedback endpoint
    @POST("Feedback")
    suspend fun sendFeedback(@Body feedback: FeedbackDto)

    // Interactive Exercise endpoints
    @GET("InteractiveExercises")
    suspend fun getAllExercises(): List<InteractiveExerciseResponse>

    @GET("InteractiveExercises/post/{postId}")
    suspend fun getExercisesByPostId(@Path("postId") postId: Int): List<InteractiveExerciseResponse>

    @GET("InteractiveExercises/{id}")
    suspend fun getExercise(@Path("id") id: Int): InteractiveExerciseResponse

    @POST("InteractiveExercises/{id}/validate")
    suspend fun validateExercise(
        @Path("id") id: Int,
        @Body request: ValidateSolutionRequest
    ): ExerciseValidationResult

    // AI chat history stored on the server (signed-in students only)
    @GET("ai/history")
    suspend fun getServerChatHistory(): List<ServerChatSession>

    @GET("ai/history/{sessionId}")
    suspend fun getServerChatMessages(@Path("sessionId") sessionId: Int): List<ServerChatMessage>

    /** Server-sent events: `data: <chunk>` lines (newlines escaped as `\\n`), ending with `data: [DONE]`. The remaining-question count comes in the `X-Remaining-Questions` header. */
    @retrofit2.http.Streaming
    @POST("ai/ask-stream")
    suspend fun askAiStream(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Body request: AiChatRequest
    ): retrofit2.Response<okhttp3.ResponseBody>

    // AI chat endpoint
    @POST("ai/ask")
    suspend fun askAi(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Body request: AiChatRequest
    ): AiChatResponse

    // AI credits purchase endpoint
    @POST("ai/credits")
    suspend fun addAiCredits(
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Body request: AddAiCreditsRequest
    ): AddAiCreditsResponse

    // AI tools endpoints
    @POST("ai/flashcards")
    suspend fun generateFlashcards(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Body request: FlashcardRequest
    ): FlashcardResponse

    @GET("ai/real-world/{postId}")
    suspend fun getRealWorldApplications(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Path("postId") postId: Int
    ): RealWorldResponse

    @GET("ai/exam-summary/{postId}")
    suspend fun getExamSummary(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Path("postId") postId: Int
    ): ExamSummaryResponse

    @GET("ai/fun-facts/{postId}")
    suspend fun getFunFacts(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Path("postId") postId: Int
    ): FunFactsResponse

    @GET("ai/exam-questions/{postId}")
    suspend fun getExamQuestions(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Path("postId") postId: Int
    ): ExamQuestionsResponse

    @GET("ai/key-terms/{postId}")
    suspend fun getKeyTerms(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Path("postId") postId: Int
    ): KeyTermsResponse

    @POST("ai/compare")
    suspend fun compareWith(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Body request: CompareRequest
    ): CompareResponse

    @POST("ai/why")
    suspend fun explainWhy(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Body request: WhyRequest
    ): WhyResponse

    @POST("ai/rewrite-grade")
    suspend fun rewriteForGrade(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Body request: RewriteGradeRequest
    ): RewriteResponse

    @POST("ai/rewrite-register")
    suspend fun rewriteForRegister(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Body request: RewriteRegisterRequest
    ): RewriteResponse

    @GET("ai/formula-vars/{postId}")
    suspend fun getFormulaVars(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Path("postId") postId: Int
    ): FormulaVarsResponse

    @GET("ai/cross-connections/{postId}")
    suspend fun getCrossConnections(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Path("postId") postId: Int
    ): CrossConnectionResponse

    @GET("ai/step-solver/{postId}")
    suspend fun getStepSolver(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Path("postId") postId: Int
    ): StepSolverResponse

    @GET("ai/concept-map/{postId}")
    suspend fun getConceptMap(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Path("postId") postId: Int
    ): ConceptMapResponse

    @POST("ai/what-if")
    suspend fun getWhatIfScenario(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Body request: WhatIfRequest
    ): WhatIfResponse

    @POST("ai/evaluate-comprehension")
    suspend fun evaluateComprehension(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Body request: EvaluateComprehensionRequest
    ): EvaluateComprehensionResponse

    @POST("ai/explain-sentence")
    suspend fun explainSentence(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Body request: ExplainSentenceRequest
    ): ExplainSentenceResponse

    @POST("ai/practice-problems")
    suspend fun generatePracticeProblems(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Body request: PracticeProblemRequest
    ): PracticeProblemResponse

    @POST("ai/evaluate-answer")
    suspend fun evaluateAnswer(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Body request: EvaluateAnswerRequest
    ): EvaluateAnswerResponse

    @GET("ai/detect-persons/{postId}")
    suspend fun detectPersons(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Path("postId") postId: Int
    ): List<String>

    @GET("ai/person")
    suspend fun getPerson(
        @retrofit2.http.Header("X-Client-Id") clientId: String,
        @retrofit2.http.Header("X-Device-Id") deviceId: String,
        @Query("name") name: String
    ): PersonResponse

    // Difficulty rating (anonymous, keyed by deviceId)
    @GET("Posts/{id}/difficulty")
    suspend fun getPostDifficulty(@Path("id") id: Int): PostDifficultyResponse

    @POST("Posts/{id}/rate-difficulty")
    suspend fun ratePostDifficulty(
        @Path("id") id: Int,
        @Body request: DifficultyRatingRequest
    ): DifficultyRatingResult

    // Article of the day / random article
    @GET("pages/article-of-day")
    suspend fun getArticleOfDay(): Post

    @GET("pages/random")
    suspend fun getRandomPost(): Post

    // Accounts (student/user only — never the admin `auth/login`)
    @POST("auth/student-login")
    suspend fun studentLogin(@Body request: LoginRequest): StudentLoginResponse

    @POST("auth/google-token")
    suspend fun googleLogin(@Body request: GoogleTokenRequest): StudentLoginResponse

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): okhttp3.ResponseBody

    @GET("auth/me")
    suspend fun getMe(): StudentProfile

    /** 409 when today's bonus was already claimed. */
    @POST("auth/daily-bonus")
    suspend fun claimDailyBonus(): DailyBonusResponse

    @POST("auth/logout-everywhere")
    suspend fun logoutEverywhere(): retrofit2.Response<Unit>

    // Signed-in user data (JWT only)
    @GET("user/bookmarks")
    suspend fun getBookmarks(): List<Int>

    @POST("user/bookmarks/{postId}")
    suspend fun addBookmark(@Path("postId") postId: Int): retrofit2.Response<Unit>

    @retrofit2.http.DELETE("user/bookmarks/{postId}")
    suspend fun removeBookmark(@Path("postId") postId: Int): retrofit2.Response<Unit>

    /** 200 with the item, or 204 (null body) when nothing is in progress. */
    @GET("user/continue-reading")
    suspend fun getContinueReading(): retrofit2.Response<ContinueReadingDto>

    /** 200 with the stored state, or 204 (null body) when the user never stored any. */
    @GET("user/game-state")
    suspend fun getGameState(): retrofit2.Response<GameStateResponse>

    /** 200 {revision, updatedAt}; 409 {revision, state} when [GameStatePutRequest.baseRevision] is stale. */
    @retrofit2.http.PUT("user/game-state")
    suspend fun putGameState(@Body request: GameStatePutRequest): retrofit2.Response<GameStatePutResponse>

    @GET("user/points")
    suspend fun getPoints(): PointsWalletResponse

    @POST("user/points/earn")
    suspend fun earnPoints(@Body request: PointsEarnRequest): PointsEarnResponse

    @POST("user/points/claim")
    suspend fun claimPoints(@Body request: PointsClaimRequest): retrofit2.Response<PointsClaimResponse>

    @GET("posts/{id}/versions")
    suspend fun getPostVersions(@Path("id") postId: Int): List<PostVersionInfo>

    /** GDPR export of the account's data as a JSON document. */
    @retrofit2.http.Streaming
    @GET("user/export")
    suspend fun exportMyData(): okhttp3.ResponseBody

    @GET("user/notes/{postId}")
    suspend fun getNote(@Path("postId") postId: Int): UserNote

    /** Empty content deletes the note. */
    @retrofit2.http.PUT("user/notes/{postId}")
    suspend fun saveNote(@Path("postId") postId: Int, @Body note: UserNote): retrofit2.Response<Unit>

    /** Permanently deletes the signed-in account and its server-side data (204). */
    @retrofit2.http.HTTP(method = "DELETE", path = "user", hasBody = true)
    suspend fun deleteAccount(@Body request: DeleteAccountRequest): retrofit2.Response<Unit>

    /** Flashcard-eligible questions, unmastered first for a signed-in student; [categoryId] includes its subtree. */
    @GET("practice/flashcards")
    suspend fun getFlashcardDeck(@retrofit2.http.Query("categoryId") categoryId: Int?, @retrofit2.http.Query("count") count: Int?): List<Question>

    /** Questions from the account's weakest categories (needs sign-in). */
    @GET("practice/recommended")
    suspend fun getRecommendedQuestions(@retrofit2.http.Query("count") count: Int?): List<Question>

    @GET("practice/stats")
    suspend fun getPracticeStats(): PracticeStats

    @POST("practice/attempt")
    suspend fun recordPracticeAttempt(@Body request: PracticeAttemptRequest): retrofit2.Response<Unit>

    @GET("user/legal-notice")
    suspend fun getLegalNotice(): LegalNoticeDto

    @POST("user/legal-notice/dismiss")
    suspend fun dismissLegalNotice(@Body request: LegalNoticeDto): retrofit2.Response<Unit>

    @retrofit2.http.PUT("user/preferred-grade")
    suspend fun setPreferredGrade(@Body request: PreferredGradeRequest): retrofit2.Response<Unit>

    @GET("user/stats")
    suspend fun getUserStats(): UserStats

    /** 204; records "active today" (the server picks the date, idempotent) for the account's streak. */
    @POST("user/activity")
    suspend fun reportActivity(): retrofit2.Response<Unit>

    @POST("user/read-progress")
    suspend fun reportReadProgress(@Body request: ReadProgressRequest): retrofit2.Response<Unit>

    // School classes (students only)
    @GET("classes")
    suspend fun getClasses(): List<SchoolClass>

    /** 204 (null body) when the student has no membership. */
    @GET("classes/mine")
    suspend fun getMyClass(): retrofit2.Response<MyClass>

    @POST("classes/join")
    suspend fun joinClass(@Body request: JoinClassRequest): MyClass

    @retrofit2.http.PUT("classes/mine/groups")
    suspend fun updateMyGroups(@Body request: UpdateMyGroupsRequest): MyClass

    /** Saves the student's Bakaláři timetable groups on their membership; 404 without a class. */
    @retrofit2.http.PUT("classes/mine/timetable-groups")
    suspend fun updateTimetableGroups(@Body request: UpdateTimetableGroupsRequest): MyClass

    @retrofit2.http.DELETE("classes/mine")
    suspend fun leaveClass(): retrofit2.Response<Unit>

    // Class duty (students only)
    /** 204 (null body) without an approved class. */
    @GET("duty/overview")
    suspend fun getDutyOverview(): retrofit2.Response<DutyOverview>

    @GET("duty/weeks")
    suspend fun getDutyWeeks(): retrofit2.Response<List<DutyWeek>>

    @GET("duty/me")
    suspend fun getMyDutyPerson(): retrofit2.Response<MyDutyPerson>

    @retrofit2.http.PUT("duty/me")
    suspend fun setMyDutyPerson(@Body request: SetMyDutyPersonRequest): MyDutyPerson

    /** Class timetable from Bakaláři; [week] is "actual" or "next". 404 for a class without a Bakaláři link. */
    @GET("timetable")
    suspend fun getTimetable(@Query("classId") classId: Int, @Query("week") week: String): TimetableWeekData

    // Personal .ics calendar feed (students only)
    @GET("calendar/sync")
    suspend fun getCalendarSync(): CalendarSync

    @retrofit2.http.PUT("calendar/sync")
    suspend fun updateCalendarSync(@Body request: UpdateCalendarSyncRequest): CalendarSync

    @POST("calendar/sync/regenerate")
    suspend fun regenerateCalendarSync(): CalendarSync

    // Scoped calendar (students only)
    @GET("events/mine")
    suspend fun getMyEvents(
        @Query("startDate") startDate: String,
        @Query("endDate") endDate: String
    ): List<Event>

    @POST("events/student")
    suspend fun createStudentEvent(@Body request: StudentEventRequest): Event

    @retrofit2.http.PUT("events/student/{id}")
    suspend fun updateStudentEvent(@Path("id") id: Int, @Body request: StudentEventRequest): retrofit2.Response<Unit>

    @retrofit2.http.DELETE("events/student/{id}")
    suspend fun deleteStudentEvent(@Path("id") id: Int): retrofit2.Response<Unit>
}
