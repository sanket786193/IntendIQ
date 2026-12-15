# user

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Profile and admin requests act on long-lived identities. Follow the conversion between the user domain and persistence before changing account status.

UserManagementService.listUsers has an ADMIN method guard and a read-only transaction. getCurrentUser takes a UserId and returns a profile. Trace the authenticated caller separately from list authorization. Mapping a page of p accounts requires at least O(p) result work. Prefer a projection if role joins multiply rows.

## Walk the boundary



[UserManagementService](../../../src/main/java/com/incidentiq/user/application/usecase/UserManagementService.java)

```java
public UserManagementService(UserRepositoryPort userRepository) {
@Transactional(readOnly = true)
public UserProfileResult getCurrentUser(UserId userId) {
User user = userRepository.findById(userId)
@PreAuthorize("hasRole('ADMIN')")
@Transactional(readOnly = true)
public PagedResponse<UserSummaryResult> listUsers(int page, int size) {
return new PagedResponse<>(
usersPage.content().stream().map(UserSummaryResult::from).toList(),
@Transactional(readOnly = true)
public boolean existsByEmail(Email email) {
@Transactional(readOnly = true)
public Optional<User> findByEmail(Email email) {
return userRepository.findByEmail(email);
@Transactional(readOnly = true)
public Optional<User> findById(UserId userId) {
return userRepository.findById(userId);
@Transactional
public User registerNewUser(User user) {
@Transactional
public User updateUser(User user) {
@Transactional(readOnly = true)
```



[UserPersistenceAdapter](../../../src/main/java/com/incidentiq/user/infrastructure/persistence/adapter/UserPersistenceAdapter.java)

```java
public UserPersistenceAdapter(
public boolean existsByEmail(Email email) {
public Optional<User> findByEmail(Email email) {
return userRepository.findByEmail(email.value()).map(mapper::toDomain);
public Optional<User> findById(UserId userId) {
return userRepository.findById(userId.value()).map(mapper::toDomain);
public List<User> findAllByIds(Collection<UUID> ids) {
return userRepository.findAllByIdIn(ids).stream().map(mapper::toDomain).toList();
public User saveNew(User user) {
RoleEntity roleEntity = roleRepository.findByName(role.name())
throw new DuplicateEmailException("Unable to register account with the provided email");
public User update(User user) {
UserEntity entity = userRepository.findById(user.getId().value())
public PagedResponse<User> findAll(int page, int size) {
.map(mapper::toDomain);
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — common. Key tables touched or relied on — users, roles, user_roles. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

[AdminUserController](../../../src/main/java/com/incidentiq/user/infrastructure/web/controller/AdminUserController.java)

```java
@RequestMapping("/api/v1/admin/users")
@GetMapping
@PreAuthorize("hasRole('ADMIN')")
```

[UserProfileController](../../../src/main/java/com/incidentiq/user/infrastructure/web/controller/UserProfileController.java)

```java
@RequestMapping("/api/v1/users")
@GetMapping("/me")
```

## Design review

Profile and admin requests act on long-lived identities. What breaks if you collapse the boundary between UserManagementService and UserPersistenceAdapter? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — A disabled user still holds a signed access token. Test expiry and revocation independently. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [UserDomainTest](../../../src/test/java/com/incidentiq/user/UserDomainTest.java), [UserManagementServiceTest](../../../src/test/java/com/incidentiq/user/UserManagementServiceTest.java), [UserPersistenceIntegrationTest](../../../src/test/java/com/incidentiq/user/UserPersistenceIntegrationTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [GetCurrentUserUseCase](../../../src/main/java/com/incidentiq/user/application/port/in/GetCurrentUserUseCase.java) · application.port.in.GetCurrentUserUseCase — interface GetCurrentUserUseCase
- [ListUsersUseCase](../../../src/main/java/com/incidentiq/user/application/port/in/ListUsersUseCase.java) · application.port.in.ListUsersUseCase — interface ListUsersUseCase
- [UserAccountManagementPort](../../../src/main/java/com/incidentiq/user/application/port/in/UserAccountManagementPort.java) · application.port.in.UserAccountManagementPort — interface UserAccountManagementPort
- [UserLookupPort](../../../src/main/java/com/incidentiq/user/application/port/in/UserLookupPort.java) · application.port.in.UserLookupPort — interface UserLookupPort
- [UserRepositoryPort](../../../src/main/java/com/incidentiq/user/application/port/out/UserRepositoryPort.java) · application.port.out.UserRepositoryPort — interface UserRepositoryPort
- [UserIdentityView](../../../src/main/java/com/incidentiq/user/application/result/UserIdentityView.java) · application.result.UserIdentityView — record UserIdentityView
- [UserProfileResult](../../../src/main/java/com/incidentiq/user/application/result/UserProfileResult.java) · application.result.UserProfileResult — from
- [UserSummaryResult](../../../src/main/java/com/incidentiq/user/application/result/UserSummaryResult.java) · application.result.UserSummaryResult — from
- [UserManagementService](../../../src/main/java/com/incidentiq/user/application/usecase/UserManagementService.java) · application.usecase.UserManagementService — getCurrentUser, listUsers, existsByEmail, findByEmail, findById, registerNewUser, updateUser, findIdentityByEmail, findIdentityById, findIdentitiesByIds
- [AccountDisabledException](../../../src/main/java/com/incidentiq/user/domain/exception/AccountDisabledException.java) · domain.exception.AccountDisabledException — class AccountDisabledException
- [AccountLockedException](../../../src/main/java/com/incidentiq/user/domain/exception/AccountLockedException.java) · domain.exception.AccountLockedException — class AccountLockedException
- [DuplicateEmailException](../../../src/main/java/com/incidentiq/user/domain/exception/DuplicateEmailException.java) · domain.exception.DuplicateEmailException — class DuplicateEmailException
- [InvalidEmailException](../../../src/main/java/com/incidentiq/user/domain/exception/InvalidEmailException.java) · domain.exception.InvalidEmailException — class InvalidEmailException
- [UserNotFoundException](../../../src/main/java/com/incidentiq/user/domain/exception/UserNotFoundException.java) · domain.exception.UserNotFoundException — class UserNotFoundException
- [Email](../../../src/main/java/com/incidentiq/user/domain/model/Email.java) · domain.model.Email — of, toString
- [Role](../../../src/main/java/com/incidentiq/user/domain/model/Role.java) · domain.model.Role — enum Role
- [User](../../../src/main/java/com/incidentiq/user/domain/model/User.java) · domain.model.User — register, reconstitute, ensureCanAuthenticate, recordSuccessfulLogin, changePassword, hasRole, getId, getFirstName, getLastName, getEmail
- [UserId](../../../src/main/java/com/incidentiq/user/domain/model/UserId.java) · domain.model.UserId — generate, of, from, toString
- [UserStatus](../../../src/main/java/com/incidentiq/user/domain/model/UserStatus.java) · domain.model.UserStatus — enum UserStatus
- [UserPersistenceAdapter](../../../src/main/java/com/incidentiq/user/infrastructure/persistence/adapter/UserPersistenceAdapter.java) · infrastructure.persistence.adapter.UserPersistenceAdapter — existsByEmail, findByEmail, findById, findAllByIds, saveNew, update, findAll
- [RoleEntity](../../../src/main/java/com/incidentiq/user/infrastructure/persistence/entity/RoleEntity.java) · infrastructure.persistence.entity.RoleEntity — getId, getName, getDescription
- [UserEntity](../../../src/main/java/com/incidentiq/user/infrastructure/persistence/entity/UserEntity.java) · infrastructure.persistence.entity.UserEntity — addRole, getId, getFirstName, getLastName, getEmail, getPasswordHash, setPasswordHash, getStatus, setStatus, getLastLoginAt
- [UserRoleEntity](../../../src/main/java/com/incidentiq/user/infrastructure/persistence/entity/UserRoleEntity.java) · infrastructure.persistence.entity.UserRoleEntity — getId, getUser, getRole, getAssignedAt, equals, hashCode
- [UserRoleId](../../../src/main/java/com/incidentiq/user/infrastructure/persistence/entity/UserRoleId.java) · infrastructure.persistence.entity.UserRoleId — getUserId, getRoleId, equals, hashCode
- [UserMapper](../../../src/main/java/com/incidentiq/user/infrastructure/persistence/mapper/UserMapper.java) · infrastructure.persistence.mapper.UserMapper — toDomain, toNewEntity
- [SpringDataRoleRepository](../../../src/main/java/com/incidentiq/user/infrastructure/persistence/repository/SpringDataRoleRepository.java) · infrastructure.persistence.repository.SpringDataRoleRepository — interface SpringDataRoleRepository
- [SpringDataUserRepository](../../../src/main/java/com/incidentiq/user/infrastructure/persistence/repository/SpringDataUserRepository.java) · infrastructure.persistence.repository.SpringDataUserRepository — interface SpringDataUserRepository
- [AdminUserController](../../../src/main/java/com/incidentiq/user/infrastructure/web/controller/AdminUserController.java) · infrastructure.web.controller.AdminUserController — listUsers
- [UserProfileController](../../../src/main/java/com/incidentiq/user/infrastructure/web/controller/UserProfileController.java) · infrastructure.web.controller.UserProfileController — getCurrentUser
- [AdminUserSummaryResponse](../../../src/main/java/com/incidentiq/user/infrastructure/web/dto/response/AdminUserSummaryResponse.java) · infrastructure.web.dto.response.AdminUserSummaryResponse — from
- [UserProfileResponse](../../../src/main/java/com/incidentiq/user/infrastructure/web/dto/response/UserProfileResponse.java) · infrastructure.web.dto.response.UserProfileResponse — from
