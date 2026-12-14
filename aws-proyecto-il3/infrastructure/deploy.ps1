param(
    [string]$Region = "us-east-1",
    [string]$StackName = "aws-proyecto-il3"
)

$ErrorActionPreference = "Stop"
$Aws = "$env:LOCALAPPDATA\Programs\Amazon\AWSCLIV2\aws.exe"
$AwsCommand = Get-Command aws -ErrorAction SilentlyContinue
if ($AwsCommand) {
    $Aws = $AwsCommand.Source
}
$Root = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$AwsProject = Resolve-Path (Join-Path $PSScriptRoot "..")

Write-Host "Deploying CloudFormation stack $StackName..."
& $Aws cloudformation deploy `
    --region $Region `
    --stack-name $StackName `
    --template-file (Join-Path $PSScriptRoot "stack.yaml") `
    --capabilities CAPABILITY_NAMED_IAM `
    --parameter-overrides "ProjectName=$StackName"

$Outputs = & $Aws cloudformation describe-stacks `
    --region $Region `
    --stack-name $StackName `
    --query "Stacks[0].Outputs" `
    --output json | ConvertFrom-Json

$Output = @{}
$Outputs | ForEach-Object { $Output[$_.OutputKey] = $_.OutputValue }

$AccountId = (& $Aws sts get-caller-identity --query Account --output text)
$SpringUri = "$AccountId.dkr.ecr.$Region.amazonaws.com/spring-service"
$FlaskUri = "$AccountId.dkr.ecr.$Region.amazonaws.com/flask-orders"

Write-Host "Building and pushing Docker images..."
& $Aws ecr get-login-password --region $Region |
    docker login --username AWS --password-stdin "$AccountId.dkr.ecr.$Region.amazonaws.com"

$GitSha = (& git -C $Root rev-parse --short HEAD).Trim()
docker build -t "${SpringUri}:${GitSha}" $Root
docker push "${SpringUri}:${GitSha}"
docker build -t "${FlaskUri}:${GitSha}" $AwsProject
docker push "${FlaskUri}:${GitSha}"

$ManagerId = $Output["ManagerInstanceId"]
$QueueUrl = $Output["QueueUrl"]
$DbHost = $Output["RDSEndpoint"]
$DbSecretArn = $Output["RDSSecretArn"]
$JwtBytes = New-Object byte[] 32
$Random = [Security.Cryptography.RandomNumberGenerator]::Create()
$Random.GetBytes($JwtBytes)
$JwtSecret = ([BitConverter]::ToString($JwtBytes)).Replace("-", "").ToLowerInvariant()
$Random.Dispose()
$Commands = @(
    "mkdir -p /opt/aws-proyecto-il3",
    "export SPRING_IMAGE='${SpringUri}:${GitSha}'",
    "export FLASK_IMAGE='${FlaskUri}:${GitSha}'",
    "export AWS_REGION='${Region}'",
    "export SQS_QUEUE_URL='${QueueUrl}'",
    "export DB_HOST='${DbHost}'",
    "export DB_SECRET_ARN='${DbSecretArn}'",
    "export JWT_SECRET='${JwtSecret}'",
    "aws secretsmanager get-secret-value --secret-id `"`$DB_SECRET_ARN`" --query SecretString --output text | jq -r .password > /opt/aws-proyecto-il3/db-password",
    "chmod 600 /opt/aws-proyecto-il3/db-password",
    "cat > /opt/aws-proyecto-il3/docker-compose.yml <<'EOF'",
    "services:",
    "  spring-service:",
    "    image: `${SPRING_IMAGE}",
    "    environment:",
    "      SPRING_PROFILES_ACTIVE: aws",
    "      DB_HOST: `${DB_HOST}",
    "      DB_PORT: `"5432`"",
    "      DB_NAME: productos",
    "      DB_USERNAME: postgres",
    "      DB_PASSWORD: `${DB_PASSWORD}",
    "      JWT_SECRET: `${JWT_SECRET}",
    "    deploy:",
    "      replicas: 2",
    "  flask-orders:",
    "    image: `${FLASK_IMAGE}",
    "    environment:",
    "      AWS_REGION: `${AWS_REGION}",
    "      SQS_QUEUE_URL: `${SQS_QUEUE_URL}",
    "    deploy:",
    "      replicas: 2",
    "networks:",
    "  default:",
    "    driver: overlay",
    "EOF",
    "export DB_PASSWORD=`$(cat /opt/aws-proyecto-il3/db-password)",
    "docker swarm init 2>/dev/null || true",
    "cd /opt/aws-proyecto-il3",
    "docker stack deploy --with-registry-auth -c docker-compose.yml $StackName",
    "docker service scale $StackName`_spring-service=2 $StackName`_flask-orders=2"
)

Write-Host "Deploying services on Docker Swarm..."
& $Aws ssm send-command `
    --region $Region `
    --instance-ids $ManagerId `
    --document-name "AWS-RunShellScript" `
    --parameters "commands=$($Commands | ConvertTo-Json -Compress)" `
    --comment "Deploy $GitSha" `
    --output json

Write-Host ""
Write-Host "Load balancer: http://$($Output['LoadBalancerDNS'])"
Write-Host "Queue URL: $($Output['QueueUrl'])"
Write-Host "Lambda ARN: $($Output['LambdaArn'])"
